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

public class LargeDownloadGuardTest {
private BaseFragment fragment;
private LaunchActivity host;
private final java.util.ArrayList<BaseFragment> owners = new java.util.ArrayList<>();
private TLRPC.Document document;
private int runs;
private BaseFragment addOwner(INavigationLayout layout) {
BaseFragment owner = new BaseFragment(); owner.activity = host; owner.layout = layout;
layout.stack.add(owner); owners.add(owner); return owner;
}
@Before public void before() {
Looper.current = Looper.MAIN;
host = LaunchActivity.instance = new LaunchActivity();
LaunchActivity.isResumed = LaunchActivity.gateAllowed = true; LaunchActivity.gateChecks = 0;
ApplicationLoader.mainInterfacePaused = false; ApplicationLoader.isScreenOn = true;
SharedConfig.appLocked = SharedConfig.isWaitingForPasscodeEnter = false;
UserConfig.instances = new UserConfig[] { new UserConfig(101), new UserConfig(202) };
owners.clear(); fragment = addOwner(host.primary);
FileLoader.instances = new FileLoader[] { new FileLoader(), new FileLoader() };
document = new TLRPC.Document(); document.id = 321; document.dc_id = 2; document.size = 101_000_000L;
NaConfig.INSTANCE.enabled.bool = true; NaConfig.INSTANCE.threshold.value = 100;
runs = 0;
}
@After public void after() {
for (BaseFragment owner : owners) {
if (owner.visible != null) owner.visible.dismiss();
if (owner.view != null) owner.view.detach();
}
Looper.current = Looper.MAIN;
}
private void run() { LargeDownloadGuard.runManualDownload(fragment, 0, document, document, 0, () -> runs++); }
@Test public void disabledGuardRunsTheManualActionImmediately() {
NaConfig.INSTANCE.enabled.bool = false; run(); assertEquals(1, runs); assertNull(fragment.visible);
}
@Test public void exactThresholdDoesNotRequireApproval() {
document.size = 100_000_000; run(); assertEquals(1, runs); assertNull(fragment.visible);
}
@Test public void largeDownloadDoesNothingUntilApprovedAndOnlyOnce() {
run(); assertEquals(0, runs); assertNotNull(fragment.visible);
AlertDialog dialog = fragment.visible; dialog.approve(); dialog.approve(); assertEquals(1, runs);
assertEquals(0, fragment.view.listenerCount());
}
@Test public void declineDoesNothingAndNextTapCanPromptAgain() {
run(); fragment.visible.decline(); assertEquals(0, runs); assertEquals(0, fragment.view.listenerCount());
run(); assertEquals(2, fragment.dialogShows); fragment.visible.approve(); assertEquals(1, runs);
}
@Test public void outsideBackDismissDoesNothingAndCleansUp() {
run(); fragment.visible.dismiss(); assertEquals(0, runs); assertEquals(0, fragment.view.listenerCount());
run(); assertEquals(2, fragment.dialogShows);
}
@Test public void repeatedTapsCoalesceAndDoNotReplaceTheExactAction() {
run(); AlertDialog dialog = fragment.visible;
LargeDownloadGuard.runManualDownload(fragment, 0, document, document, 0, () -> runs += 100);
assertSame(dialog, fragment.visible); assertEquals(1, fragment.dialogShows);
dialog.approve(); assertEquals(1, runs);
}
@Test public void convenienceApiPreservesIdentityPriorityAndCacheMetadata() {
Object parent = new Object();
LargeDownloadGuard.downloadDocument(fragment, 0, document, parent, 7, 2);
FileLoader loader = FileLoader.instances[0]; assertEquals(0, loader.loads);
fragment.visible.approve(); assertEquals(1, loader.loads); assertSame(document, loader.document);
assertSame(parent, loader.parent); assertEquals(7, loader.priority); assertEquals(2, loader.cache);
}
@Test public void existingLoadingOperationIsNotPausedOrPrompted() {
FileLoader.instances[0].loading = true; run(); assertEquals(1, runs); assertNull(fragment.visible);
assertTrue(FileLoader.instances[0].loading);
}
@Test public void anotherModalIsNotDismissedOrReplaced() {
AlertDialog other = new AlertDialog(); fragment.showDialog(other); run();
assertEquals(0, runs); assertSame(other, fragment.visible); assertTrue(other.isShowing());
}
@Test public void pausedFragmentNeverEnqueuesEvenWithGuardDisabled() {
fragment.paused = true; NaConfig.INSTANCE.enabled.bool = false; run(); assertEquals(0, runs);
}
@Test public void detachedOrHiddenViewNeverPromptsOrRuns() {
fragment.view.attached = false; run(); fragment.view.attached = true; fragment.view.shown = false; run();
assertEquals(0, runs); assertNull(fragment.visible);
}
@Test public void finishedOrDestroyedUiNeverRuns() {
fragment.isFinished = true; run(); fragment.isFinished = false; fragment.activity.destroyed = true; run();
assertEquals(0, runs); assertNull(fragment.visible);
}
@Test public void transitionsAndSwipesNeverPrompt() {
fragment.layout.transition = true; run(); fragment.layout.transition = false; fragment.layout.swipe = true; run();
assertEquals(0, runs); assertNull(fragment.visible);
}
@Test public void sheetOwnershipIsRejectedInsteadOfLeakingTheContinuation() {
fragment.sheets = true; run(); assertEquals(0, runs); assertNull(fragment.visible);
assertEquals(0, fragment.view.listenerCount());
}
@Test public void wrongAccountDoesNotRunEvenWithGuardDisabled() {
fragment.account = 1; NaConfig.INSTANCE.enabled.bool = false; run(); assertEquals(0, runs);
}
@Test public void accountChangeBeforeApprovalDropsTheAction() {
run(); fragment.account = 1; fragment.visible.approve(); assertEquals(0, runs);
}
@Test public void navigationBeforeApprovalDropsTheAction() {
run(); AlertDialog dialog = fragment.visible;
addOwner(host.primary); dialog.approve(); assertEquals(0, runs);
}
@Test public void detachCancelsAndReleasesThePendingClosure() {
run(); AlertDialog dialog = fragment.visible; fragment.view.detach();
assertFalse(dialog.isShowing()); assertEquals(0, runs); assertEquals(0, fragment.view.listenerCount());
fragment.view.attached = true; run(); assertEquals(2, fragment.dialogShows); fragment.visible.approve();
assertEquals(1, runs);
}
@Test public void refusedDialogShowCleansUpAndCanRetry() {
fragment.rejectDialog = true; run(); assertEquals(0, runs); assertEquals(0, fragment.view.listenerCount());
fragment.rejectDialog = false; run(); assertNotNull(fragment.visible); fragment.visible.approve(); assertEquals(1, runs);
}
@Test public void throwingDialogShowCleansUpAndCanRetry() {
fragment.throwDialog = true; run(); assertEquals(0, runs); assertEquals(0, fragment.view.listenerCount());
fragment.throwDialog = false; run(); assertNotNull(fragment.visible); fragment.visible.approve(); assertEquals(1, runs);
}
@Test public void nullFragmentResolvesCurrentManualUi() {
LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
assertNotNull(fragment.visible); fragment.visible.approve(); assertEquals(1, runs);
}
@Test public void missingCurrentUiDoesNotDownloadSilently() {
LaunchActivity.instance = null;
LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++); assertEquals(0, runs);
}
@Test public void completeLocalFileIsBypassedButTruncatedFinalNeedsApproval() throws Exception {
NaConfig.INSTANCE.threshold.value = 1; document.size = 2_000_000;
File file = Files.createTempFile("large-guard-test", ".bin").toFile();
try {
document.localPath = file.toString();
try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
run(); assertEquals(1, runs); assertNull(fragment.visible);
try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(10); }
run(); assertEquals(1, runs); assertNotNull(fragment.visible);
} finally { Files.deleteIfExists(file.toPath()); }
}
@Test public void localMessageAttachPathBypassesApproval() throws Exception {
NaConfig.INSTANCE.threshold.value = 1; document.size = 2_000_000;
File file = Files.createTempFile("large-guard-message", ".bin").toFile();
try {
try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
MessageObject message = new MessageObject(); message.document = document; message.messageOwner.attachPath = file.toString();
LargeDownloadGuard.runManualDownload(fragment, message, () -> runs++);
assertEquals(1, runs); assertNull(fragment.visible);
} finally { Files.deleteIfExists(file.toPath()); }
}
@Test public void unrelatedParentAttachPathCannotBypassSiblingConfirmation() throws Exception {
NaConfig.INSTANCE.threshold.value = 1; document.size = 2_000_000;
File file = Files.createTempFile("large-guard-sibling", ".bin").toFile();
try {
try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
MessageObject parent = new MessageObject(); parent.document = new TLRPC.Document();
parent.document.dc_id = document.dc_id; parent.document.id = document.id + 1;
parent.messageOwner.attachPath = file.toString();
LargeDownloadGuard.runManualDownload(fragment, 0, document, parent, 0, () -> runs++);
assertEquals(0, runs); assertNotNull(fragment.visible);
fragment.visible.approve(); assertEquals(1, runs);
} finally { Files.deleteIfExists(file.toPath()); }
}
@Test public void sameDocumentIdentityWithAnotherWrapperCanUseTheParentAttachPath() throws Exception {
NaConfig.INSTANCE.threshold.value = 1; document.size = 2_000_000;
File file = Files.createTempFile("large-guard-wrapper", ".bin").toFile();
try {
try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
MessageObject parent = new MessageObject(); parent.document = new TLRPC.Document();
parent.document.dc_id = document.dc_id; parent.document.id = document.id;
parent.messageOwner.attachPath = file.toString();
LargeDownloadGuard.runManualDownload(fragment, 0, document, parent, 0, () -> runs++);
assertEquals(1, runs); assertNull(fragment.visible);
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
fragment.visible.select(2); assertEquals(500, NaConfig.INSTANCE.threshold.value); assertEquals(1, runs);
LargeDownloadGuard.showThresholdPicker(fragment, null); fragment.visible.select(0);
assertEquals(50, NaConfig.INSTANCE.threshold.value);
}
@Test public void invalidNonpositiveThresholdFallsBackToOneHundredMb() {
NaConfig.INSTANCE.threshold.value = 0; assertEquals(100, LargeDownloadGuard.getThresholdMb());
NaConfig.INSTANCE.threshold.value = -7; assertEquals(100_000_000L, LargeDownloadGuard.getThresholdBytes());
int[] choices = LargeDownloadGuard.getThresholdChoicesMb(); choices[0] = 1;
assertEquals(50, LargeDownloadGuard.getThresholdChoicesMb()[0]);
}
@Test public void backgroundThreadIsRejectedBeforeAnyAction() {
Looper.current = new Looper();
try { run(); fail("must reject non-UI caller"); } catch (IllegalStateException expected) {}
assertEquals(0, runs); assertNull(fragment.visible);
}

@Test public void explicitRightPaneOwnsItsDialogInsteadOfThePrimaryFragment() {
host.right = new INavigationLayout(); BaseFragment right = addOwner(host.right);
LargeDownloadGuard.runManualDownload(right, 0, document, null, 0, () -> runs++);
assertNotNull(right.visible); assertNull(fragment.visible); assertEquals(0, fragment.dialogShows);
right.visible.approve(); assertEquals(1, runs);
}
@Test public void nullOwnerPrefersTheVisibleRightPane() {
host.right = new INavigationLayout(); BaseFragment right = addOwner(host.right);
LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
assertNotNull(right.visible); assertNull(fragment.visible); right.visible.approve(); assertEquals(1, runs);
}
@Test public void nullOwnerPrefersLayersOverRightAndPrimary() {
host.right = new INavigationLayout(); BaseFragment right = addOwner(host.right);
host.layers = new INavigationLayout(); BaseFragment layer = addOwner(host.layers);
LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
assertNotNull(layer.visible); assertNull(right.visible); assertNull(fragment.visible);
layer.visible.approve(); assertEquals(1, runs);
}
@Test public void nullOwnerPrefersTheTopSheetStackOverEveryPane() {
host.layers = new INavigationLayout(); BaseFragment layer = addOwner(host.layers);
INavigationLayout lower = new INavigationLayout(); BaseFragment lowerOwner = addOwner(lower);
INavigationLayout upper = new INavigationLayout(); BaseFragment upperOwner = addOwner(upper);
host.sheetFragmentsStack.add(lower); host.sheetFragmentsStack.add(upper);
LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
assertNotNull(upperOwner.visible); assertNull(lowerOwner.visible); assertNull(layer.visible);
upperOwner.visible.approve(); assertEquals(1, runs);
}
@Test public void selectedMainTabsChildOwnsItsOwnDialog() {
org.telegram.ui.MainTabsActivity tabs = new org.telegram.ui.MainTabsActivity();
tabs.activity = host; tabs.layout = host.primary; host.primary.stack.clear(); host.primary.stack.add(tabs);
tabs.selected = fragment;
LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
assertNotNull(fragment.visible); assertNull(tabs.visible); fragment.visible.approve(); assertEquals(1, runs);
}
@Test public void hiddenRightPaneDoesNotStealPrimaryOwnership() {
host.right = new INavigationLayout(); BaseFragment right = addOwner(host.right); host.right.view.shown = false;
LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
assertNotNull(fragment.visible); assertNull(right.visible); fragment.visible.approve(); assertEquals(1, runs);
}
@Test public void hiddenCoveringLayerCannotFallBackToUnrelatedPrimary() {
host.layers = new INavigationLayout(); BaseFragment layer = addOwner(host.layers); host.layers.view.shown = false;
LargeDownloadGuard.runManualDownload(null, 0, document, null, 0, () -> runs++);
assertNull(fragment.visible); assertNull(layer.visible); assertEquals(0, runs);
}
@Test public void primaryFragmentIsRejectedWhenRightPaneCoversIt() {
host.right = new INavigationLayout(); addOwner(host.right); NaConfig.INSTANCE.enabled.bool = false;
run(); assertEquals(0, runs); assertNull(fragment.visible);
}
@Test public void paneSwitchBeforeApprovalRechecksTheSharedGate() {
run(); AlertDialog dialog = fragment.visible; int checks = LaunchActivity.gateChecks;
host.right = new INavigationLayout(); addOwner(host.right); dialog.approve();
assertEquals(0, runs); assertTrue(LaunchActivity.gateChecks > checks);
}
@Test public void sharedGateRejectionIsHonoredEvenWithoutAThresholdPrompt() {
LaunchActivity.gateAllowed = false; NaConfig.INSTANCE.enabled.bool = false;
run(); assertEquals(0, runs); assertTrue(LaunchActivity.gateChecks > 0);
}
@Test public void sharedGateIsReadAgainOnPositiveEvenIfTheSameFragmentRemains() {
run(); AlertDialog dialog = fragment.visible; LaunchActivity.gateAllowed = false;
dialog.approve(); assertEquals(0, runs); assertEquals(0, fragment.view.listenerCount());
}
@Test public void primaryModalCannotBeBorrowedByTheRightPane() {
host.right = new INavigationLayout(); BaseFragment right = addOwner(host.right);
AlertDialog other = new AlertDialog(); fragment.showDialog(other);
LargeDownloadGuard.runManualDownload(right, 0, document, null, 0, () -> runs++);
assertSame(other, fragment.visible); assertTrue(other.showing); assertNull(right.visible); assertEquals(0, runs);
}
@Test public void primarySheetsAndStoriesCoverTheRightPane() {
host.right = new INavigationLayout(); BaseFragment right = addOwner(host.right);
fragment.sheets = true; LargeDownloadGuard.runManualDownload(right, 0, document, null, 0, () -> runs++);
fragment.sheets = false; fragment.story = true;
LargeDownloadGuard.runManualDownload(right, 0, document, null, 0, () -> runs++);
assertNull(right.visible); assertEquals(0, runs);
}
@Test public void tabsContainerModalCannotBeReplacedByTheSelectedChild() {
org.telegram.ui.MainTabsActivity tabs = new org.telegram.ui.MainTabsActivity(); tabs.activity = host;
tabs.layout = host.primary; tabs.selected = fragment; host.primary.stack.clear(); host.primary.stack.add(tabs);
AlertDialog other = new AlertDialog(); tabs.showDialog(other); run();
assertEquals(0, runs); assertNull(fragment.visible); assertSame(other, tabs.visible); other.dismiss();
}
@Test public void foregroundAndScreenAreRequiredEvenWithGuardDisabled() {
NaConfig.INSTANCE.enabled.bool = false;
LaunchActivity.isResumed = false; run(); LaunchActivity.isResumed = true;
ApplicationLoader.mainInterfacePaused = true; run(); ApplicationLoader.mainInterfacePaused = false;
ApplicationLoader.isScreenOn = false; run(); assertEquals(0, runs); assertNull(fragment.visible);
}
@Test public void backgroundingWhilePromptIsOpenDropsApproval() {
run(); AlertDialog dialog = fragment.visible; ApplicationLoader.mainInterfacePaused = true;
dialog.approve(); assertEquals(0, runs);
}
@Test public void screenOffWhilePromptIsOpenDropsApproval() {
run(); AlertDialog dialog = fragment.visible; ApplicationLoader.isScreenOn = false;
dialog.approve(); assertEquals(0, runs);
}
@Test public void passcodeFlagsRejectImmediateActions() {
NaConfig.INSTANCE.enabled.bool = false; SharedConfig.appLocked = true; run();
SharedConfig.appLocked = false; SharedConfig.isWaitingForPasscodeEnter = true; run(); assertEquals(0, runs);
}
@Test public void lockingWhilePromptIsOpenDropsApproval() {
run(); AlertDialog dialog = fragment.visible; SharedConfig.appLocked = true;
dialog.approve(); assertEquals(0, runs);
}
@Test public void waitingForPasscodeWhilePromptIsOpenDropsApproval() {
run(); AlertDialog dialog = fragment.visible; SharedConfig.isWaitingForPasscodeEnter = true;
dialog.approve(); assertEquals(0, runs);
}
@Test public void coveringContentViewerAndPasscodeAreRejectedBySharedGate() {
NaConfig.INSTANCE.enabled.bool = false; host.coveringViewer = true; run();
host.coveringViewer = false; host.passcodeVisible = true; run(); assertEquals(0, runs);
}
@Test public void previewAndPassivePreviewNeverRunManualActions() {
NaConfig.INSTANCE.enabled.bool = false; fragment.preview = true; run(); fragment.preview = false;
fragment.layout.preview = true; run(); fragment.layout.preview = false;
fragment.layout.passivePreview = true; run(); fragment.layout.passivePreview = false;
fragment.layout.previewAnimation = true; run(); assertEquals(0, runs);
}
@Test public void previewStartingAfterPromptDropsApproval() {
run(); AlertDialog dialog = fragment.visible; fragment.layout.previewAnimation = true;
dialog.approve(); assertEquals(0, runs);
}
@Test public void positiveCallbacksDoNotRequireActivityOrViewWindowFocus() {
run(); fragment.activity.focus = false; fragment.view.focus = false;
fragment.visible.approve(); assertEquals(1, runs);
}
@Test public void deactivatedZeroAndNegativeOwnersNeverRun() {
NaConfig.INSTANCE.enabled.bool = false; UserConfig.instances[0].activated = false; run();
UserConfig.instances[0].activated = true; UserConfig.instances[0].userId = 0; run();
UserConfig.instances[0].userId = -8; run(); assertEquals(0, runs);
}
@Test public void logoutWhilePromptIsOpenDropsApproval() {
run(); UserConfig.instances[0].activated = false; fragment.visible.approve(); assertEquals(0, runs);
}
@Test public void reloginAsAnotherOwnerInTheSameSlotDropsStaleApproval() {
run(); UserConfig.instances[0] = new UserConfig(303); fragment.visible.approve(); assertEquals(0, runs);
}
@Test public void anotherSlotWithTheSameOwnerCannotApproveOriginalOperation() {
run(); fragment.account = 1; UserConfig.instances[1].userId = UserConfig.instances[0].userId;
fragment.visible.approve(); assertEquals(0, runs);
}
@Test public void newOwnersPromptDoesNotCoalesceWithTheOldOwnersPendingKey() {
run(); AlertDialog old = fragment.visible; UserConfig.instances[0] = new UserConfig(303);
BaseFragment next = addOwner(host.primary);
LargeDownloadGuard.runManualDownload(next, 0, document, null, 0, () -> runs += 10);
assertNotNull(next.visible); old.approve(); assertEquals(0, runs);
next.visible.approve(); assertEquals(10, runs);
}
@Test public void replacedViewCannotApproveAndRemovesTheOriginalViewsListener() {
run(); AlertDialog dialog = fragment.visible; android.view.View original = fragment.view;
fragment.view = new android.view.View(); dialog.approve();
assertEquals(0, runs); assertEquals(0, original.listenerCount());
}
@Test public void invalidPickerIndicesCannotWriteOrNotify() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); fragment.visible.select(-1);
assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); fragment.visible.select(4);
assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
}
@Test public void pickerSelectionIsOneShotAndDoesNotRequireFocus() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); AlertDialog dialog = fragment.visible;
fragment.activity.focus = false; fragment.view.focus = false; dialog.select(0); dialog.select(3);
assertEquals(50, NaConfig.INSTANCE.threshold.value); assertEquals(1, runs);
}
@Test public void pickerAccountSlotChangeDropsTheWriteAndNotification() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); fragment.account = 1;
fragment.visible.select(0); assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
}
@Test public void pickerReloginInTheSameSlotDropsTheWriteAndNotification() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); UserConfig.instances[0] = new UserConfig(404);
fragment.visible.select(0); assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
}
@Test public void pickerLogoutDropsTheWriteAndNotification() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); UserConfig.instances[0].activated = false;
fragment.visible.select(0); assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
}
@Test public void pickerRechecksNavigationGateAndLockBeforeWriting() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); AlertDialog dialog = fragment.visible;
LaunchActivity.gateAllowed = false; dialog.select(0);
assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
LaunchActivity.gateAllowed = true; LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++);
SharedConfig.isWaitingForPasscodeEnter = true; fragment.visible.select(0);
assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
}
@Test public void pickerDetachDismissesAndReleasesCallback() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); AlertDialog dialog = fragment.visible;
fragment.view.detach(); assertFalse(dialog.showing); assertEquals(0, fragment.view.listenerCount());
dialog.select(0); assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
}
@Test public void pickerRefusedShowCleansUpAndCanRetry() {
fragment.rejectDialog = true; LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++);
assertEquals(0, fragment.view.listenerCount()); fragment.rejectDialog = false;
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); fragment.visible.select(3);
assertEquals(1000, NaConfig.INSTANCE.threshold.value); assertEquals(1, runs);
}
@Test public void nullPickerOwnerUsesTheVisibleRightPane() {
host.right = new INavigationLayout(); BaseFragment right = addOwner(host.right);
LargeDownloadGuard.showThresholdPicker(null, () -> runs++); assertNull(fragment.visible); assertNotNull(right.visible);
right.visible.select(0); assertEquals(50, NaConfig.INSTANCE.threshold.value); assertEquals(1, runs);
}
@Test public void pickerCannotShowForALoggedOutOrHiddenOwner() {
UserConfig.instances[0].activated = false; LargeDownloadGuard.showThresholdPicker(fragment, null);
assertNull(fragment.visible); UserConfig.instances[0].activated = true; fragment.view.shown = false;
LargeDownloadGuard.showThresholdPicker(fragment, null); assertNull(fragment.visible);
}
@Test public void pickerBackgroundAndScreenChangesDropTheWrite() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); AlertDialog dialog = fragment.visible;
ApplicationLoader.mainInterfacePaused = true; dialog.select(0);
assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
ApplicationLoader.mainInterfacePaused = false; LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++);
ApplicationLoader.isScreenOn = false; fragment.visible.select(0);
assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs);
}
@Test public void pickerViewReplacementDropsWriteAndCleansOriginalListener() {
LargeDownloadGuard.showThresholdPicker(fragment, () -> runs++); AlertDialog dialog = fragment.visible;
android.view.View original = fragment.view; fragment.view = new android.view.View(); dialog.select(0);
assertEquals(100, NaConfig.INSTANCE.threshold.value); assertEquals(0, runs); assertEquals(0, original.listenerCount());
}
@Test public void largePositiveMbValuesUseLongMultiplicationWithoutOverflow() {
NaConfig.INSTANCE.threshold.value = Integer.MAX_VALUE;
assertEquals(2_147_483_647_000_000L, LargeDownloadGuard.getThresholdBytes());
}
}
