package xyz.nextalone.nagram.transfer;

import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import android.os.Looper;
import org.telegram.messenger.*;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.*;
import org.telegram.ui.LaunchActivity;
import xyz.nextalone.nagram.NaConfig;

// Snapshot of the original 30 helper tests used with the call-site handoff.
// Independent fixtures: the broader transfer/guard suite remains owned separately.
public class LargeDownloadGuardTest {
    private BaseFragment fragment;
    private TLRPC.Document document;
    private int runs;

    @Before public void before() {
        Looper.current = Looper.MAIN;
        fragment = new BaseFragment();
        LaunchActivity.last = LaunchActivity.included = fragment;
        FileLoader.instances = new FileLoader[]{new FileLoader(), new FileLoader()};
        document = new TLRPC.Document();
        document.id = 321;
        document.dc_id = 2;
        document.size = 101_000_000L;
        NaConfig.INSTANCE.enabled.bool = true;
        NaConfig.INSTANCE.threshold.value = 100;
        runs = 0;
    }

    @After public void after() {
        if (fragment.visible != null) fragment.visible.dismiss();
        fragment.view.detach();
        Looper.current = Looper.MAIN;
    }

    private void run() {
        LargeDownloadGuard.runManualDownload(fragment, 0, document, document, 0, () -> runs++);
    }

    @Test public void disabledGuardRunsTheManualActionImmediately() {
        NaConfig.INSTANCE.enabled.bool = false;
        run();
        assertEquals(1, runs);
        assertNull(fragment.visible);
    }

    @Test public void exactThresholdDoesNotRequireApproval() {
        document.size = 100_000_000;
        run();
        assertEquals(1, runs);
        assertNull(fragment.visible);
    }

    @Test public void largeDownloadDoesNothingUntilApprovedAndOnlyOnce() {
        run();
        assertEquals(0, runs);
        assertNotNull(fragment.visible);
        AlertDialog dialog = fragment.visible;
        dialog.approve();
        dialog.approve();
        assertEquals(1, runs);
        assertEquals(0, fragment.view.listenerCount());
    }

    @Test public void declineDoesNothingAndNextTapCanPromptAgain() {
        run();
        fragment.visible.decline();
        assertEquals(0, runs);
        assertEquals(0, fragment.view.listenerCount());
        run();
        assertEquals(2, fragment.dialogShows);
        fragment.visible.approve();
        assertEquals(1, runs);
    }

    @Test public void outsideBackDismissDoesNothingAndCleansUp() {
        run();
        fragment.visible.dismiss();
        assertEquals(0, runs);
        assertEquals(0, fragment.view.listenerCount());
        run();
        assertEquals(2, fragment.dialogShows);
    }

    @Test public void repeatedTapsCoalesceAndDoNotReplaceTheExactAction() {
        run();
        AlertDialog dialog = fragment.visible;
        LargeDownloadGuard.runManualDownload(fragment, 0, document, document, 0, () -> runs += 100);
        assertSame(dialog, fragment.visible);
        assertEquals(1, fragment.dialogShows);
        dialog.approve();
        assertEquals(1, runs);
    }

    @Test public void convenienceApiPreservesIdentityPriorityAndCacheMetadata() {
        Object parent = new Object();
        LargeDownloadGuard.downloadDocument(fragment, 0, document, parent, 7, 2);
        FileLoader loader = FileLoader.instances[0];
        assertEquals(0, loader.loads);
        fragment.visible.approve();
        assertEquals(1, loader.loads);
        assertSame(document, loader.document);
        assertSame(parent, loader.parent);
        assertEquals(7, loader.priority);
        assertEquals(2, loader.cache);
    }

    @Test public void existingLoadingOperationIsNotPausedOrPrompted() {
        FileLoader.instances[0].loading = true;
        run();
        assertEquals(1, runs);
        assertNull(fragment.visible);
        assertTrue(FileLoader.instances[0].loading);
    }

    @Test public void anotherModalIsNotDismissedOrReplaced() {
        AlertDialog other = new AlertDialog();
        fragment.showDialog(other);
        run();
        assertEquals(0, runs);
        assertSame(other, fragment.visible);
        assertTrue(other.isShowing());
    }

    @Test public void pausedFragmentNeverEnqueuesEvenWithGuardDisabled() {
        fragment.paused = true;
        NaConfig.INSTANCE.enabled.bool = false;
        run();
        assertEquals(0, runs);
    }

    @Test public void detachedOrHiddenViewNeverPromptsOrRuns() {
        fragment.view.attached = false;
        run();
        fragment.view.attached = true;
        fragment.view.shown = false;
        run();
        assertEquals(0, runs);
        assertNull(fragment.visible);
    }

    @Test public void finishedOrDestroyedUiNeverRuns() {
        fragment.isFinished = true;
        run();
        fragment.isFinished = false;
        fragment.activity.destroyed = true;
        run();
        assertEquals(0, runs);
        assertNull(fragment.visible);
    }

    @Test public void transitionsAndSwipesNeverPrompt() {
        fragment.layout.transition = true;
        run();
        fragment.layout.transition = false;
        fragment.layout.swipe = true;
        run();
        assertEquals(0, runs);
        assertNull(fragment.visible);
    }

    @Test public void sheetOwnershipIsRejectedInsteadOfLeakingTheContinuation() {
        fragment.sheets = true;
        run();
        assertEquals(0, runs);
        assertNull(fragment.visible);
        assertEquals(0, fragment.view.listenerCount());
    }

    @Test public void wrongAccountDoesNotRunEvenWithGuardDisabled() {
        fragment.account = 1;
        NaConfig.INSTANCE.enabled.bool = false;
        run();
        assertEquals(0, runs);
    }

    @Test public void accountChangeBeforeApprovalDropsTheAction() {
        run();
        fragment.account = 1;
        fragment.visible.approve();
        assertEquals(0, runs);
    }

    @Test public void navigationBeforeApprovalDropsTheAction() {
        run();
        AlertDialog dialog = fragment.visible;
        LaunchActivity.last = LaunchActivity.included = new BaseFragment();
        dialog.approve();
        assertEquals(0, runs);
    }

    @Test public void detachCancelsAndReleasesThePendingClosure() {
        run();
        AlertDialog dialog = fragment.visible;
        fragment.view.detach();
        assertFalse(dialog.isShowing());
        assertEquals(0, runs);
        assertEquals(0, fragment.view.listenerCount());
        fragment.view.attached = true;
        run();
        assertEquals(2, fragment.dialogShows);
        fragment.visible.approve();
        assertEquals(1, runs);
    }

    @Test public void refusedDialogShowCleansUpAndCanRetry() {
        fragment.rejectDialog = true;
        run();
        assertEquals(0, runs);
        assertEquals(0, fragment.view.listenerCount());
        fragment.rejectDialog = false;
        run();
        assertNotNull(fragment.visible);
        fragment.visible.approve();
        assertEquals(1, runs);
    }

    @Test public void throwingDialogShowCleansUpAndCanRetry() {
        fragment.throwDialog = true;
        run();
        assertEquals(0, runs);
        assertEquals(0, fragment.view.listenerCount());
        fragment.throwDialog = false;
        run();
        assertNotNull(fragment.visible);
        fragment.visible.approve();
        assertEquals(1, runs);
    }

    @Test public void nullFragmentResolvesCurrentManualUi() {
        LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
        assertNotNull(fragment.visible);
        fragment.visible.approve();
        assertEquals(1, runs);
    }

    @Test public void missingCurrentUiDoesNotDownloadSilently() {
        LaunchActivity.last = LaunchActivity.included = null;
        LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
        assertEquals(0, runs);
    }

    @Test public void completeLocalFileIsBypassedButTruncatedFinalNeedsApproval() throws Exception {
        NaConfig.INSTANCE.threshold.value = 1;
        document.size = 2_000_000;
        File file = Files.createTempFile("large-guard-test", ".bin").toFile();
        try {
            document.localPath = file.toString();
            try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
            run();
            assertEquals(1, runs);
            assertNull(fragment.visible);
            try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(10); }
            run();
            assertEquals(1, runs);
            assertNotNull(fragment.visible);
        } finally { Files.deleteIfExists(file.toPath()); }
    }

    @Test public void localMessageAttachPathBypassesApproval() throws Exception {
        NaConfig.INSTANCE.threshold.value = 1;
        document.size = 2_000_000;
        File file = Files.createTempFile("large-guard-message", ".bin").toFile();
        try {
            try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
            MessageObject message = new MessageObject();
            message.document = document;
            message.messageOwner.attachPath = file.toString();
            LargeDownloadGuard.runManualDownload(fragment, message, () -> runs++);
            assertEquals(1, runs);
            assertNull(fragment.visible);
        } finally { Files.deleteIfExists(file.toPath()); }
    }

    @Test public void unrelatedParentAttachPathCannotBypassSiblingConfirmation() throws Exception {
        NaConfig.INSTANCE.threshold.value = 1;
        document.size = 2_000_000;
        File file = Files.createTempFile("large-guard-sibling", ".bin").toFile();
        try {
            try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
            MessageObject parent = new MessageObject();
            parent.document = new TLRPC.Document();
            parent.document.dc_id = document.dc_id;
            parent.document.id = document.id + 1;
            parent.messageOwner.attachPath = file.toString();
            LargeDownloadGuard.runManualDownload(fragment, 0, document, parent, 0, () -> runs++);
            assertEquals(0, runs);
            assertNotNull(fragment.visible);
            fragment.visible.approve();
            assertEquals(1, runs);
        } finally { Files.deleteIfExists(file.toPath()); }
    }

    @Test public void sameDocumentIdentityWithAnotherWrapperCanUseTheParentAttachPath() throws Exception {
        NaConfig.INSTANCE.threshold.value = 1;
        document.size = 2_000_000;
        File file = Files.createTempFile("large-guard-wrapper", ".bin").toFile();
        try {
            try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
            MessageObject parent = new MessageObject();
            parent.document = new TLRPC.Document();
            parent.document.dc_id = document.dc_id;
            parent.document.id = document.id;
            parent.messageOwner.attachPath = file.toString();
            LargeDownloadGuard.runManualDownload(fragment, 0, document, parent, 0, () -> runs++);
            assertEquals(1, runs);
            assertNull(fragment.visible);
        } finally { Files.deleteIfExists(file.toPath()); }
    }

    @Test public void queriesOnlyTheExplicitAccountsFileDatabase() {
        fragment.account = 1;
        LargeDownloadGuard.runManualDownload(fragment, 1, document, null, 0, () -> runs++);
        assertEquals(0, FileLoader.instances[0].database.queries);
        assertEquals(1, FileLoader.instances[1].database.queries);
        assertNotNull(fragment.visible);
    }

    @Test public void thresholdIsDecimalMbAndPickerSavesActualValueNotIndex() {
        NaConfig.INSTANCE.threshold.value = 500;
        assertEquals(500_000_000L, LargeDownloadGuard.getThresholdBytes());
        LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++);
        fragment.visible.select(2);
        assertEquals(500, NaConfig.INSTANCE.threshold.value);
        assertEquals(1, runs);
        LargeDownloadGuard.showThresholdPicker(fragment, null);
        fragment.visible.select(0);
        assertEquals(50, NaConfig.INSTANCE.threshold.value);
    }

    @Test public void invalidNonpositiveThresholdFallsBackToOneHundredMb() {
        NaConfig.INSTANCE.threshold.value = 0;
        assertEquals(100, LargeDownloadGuard.getThresholdMb());
        NaConfig.INSTANCE.threshold.value = -7;
        assertEquals(100_000_000L, LargeDownloadGuard.getThresholdBytes());
        int[] choices = LargeDownloadGuard.getThresholdChoicesMb();
        choices[0] = 1;
        assertEquals(50, LargeDownloadGuard.getThresholdChoicesMb()[0]);
    }

    @Test public void backgroundThreadIsRejectedBeforeAnyAction() {
        Looper.current = new Looper();
        try {
            run();
            fail("must reject non-UI caller");
        } catch (IllegalStateException expected) {}
        assertEquals(0, runs);
        assertNull(fragment.visible);
    }
}
