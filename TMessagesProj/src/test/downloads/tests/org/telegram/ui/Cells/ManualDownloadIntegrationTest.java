package org.telegram.ui.Cells;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.util.function.Consumer;
import org.junit.*;
import static org.junit.Assert.*;
import org.telegram.messenger.*;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.*;
import org.telegram.ui.LaunchActivity;
import xyz.nextalone.nagram.NaConfig;

// The original 30 call-site tests, using unchanged methods extracted at runner invocation.
@SuppressWarnings({"unchecked", "rawtypes"})
public class ManualDownloadIntegrationTest {
    BaseFragment owner;
    ChatMessageCell chat;
    SharedDocumentCell row;
    MessageObject message;
    TLRPC.Document document;

    @Before public void setup() {
        owner = new BaseFragment();
        LaunchActivity.last = LaunchActivity.included = owner;
        FileLoader.instances = new FileLoader[]{new FileLoader(), new FileLoader()};
        NaConfig.INSTANCE.enabled.bool = true;
        NaConfig.INSTANCE.threshold.value = 100;
        document = new TLRPC.Document();
        document.id = 90;
        document.dc_id = 2;
        document.size = 200_000_000L;
        message = new MessageObject();
        message.document = document;
        chat = new ChatMessageCell();
        chat.currentMessageObject = message;
        chat.documentAttach = document;
        row = new SharedDocumentCell();
        row.message = message;
    }

    @After public void cleanup() {
        if (owner.visible != null) owner.visible.dismiss();
        owner.view.detach();
    }

    void unchanged() {
        assertFalse(message.putInDownloadsStore);
        assertTrue(message.loadingCancelled);
        assertEquals(0, FileLoader.instances[0].loads);
        assertEquals(0, FileLoader.instances[1].loads);
        assertEquals(0, chat.radialProgress.changes);
        assertEquals(0, chat.videoRadialProgress.changes);
        assertEquals(0, chat.photoImage.changes);
        assertEquals(0, chat.invalidations);
        assertEquals(0, chat.layouts);
        assertEquals(0, row.updates);
    }

    void loadArgs(int priority, int cache) {
        FileLoader loader = FileLoader.instances[0];
        assertEquals(1, loader.loads);
        assertSame(document, loader.document);
        assertSame(message, loader.parent);
        assertEquals(priority, loader.priority);
        assertEquals(cache, loader.cache);
    }

    void approveMain(int priority, int cache) {
        chat.didPressButton(true, false);
        unchanged();
        assertNotNull(owner.visible);
        AlertDialog dialog = owner.visible;
        dialog.approve();
        dialog.approve();
        assertTrue(message.putInDownloadsStore);
        assertFalse(message.loadingCancelled);
        assertEquals(1, chat.buttonState);
        loadArgs(priority, cache);
    }

    @Test public void mainFileWaitsBeforeEveryMutationAndRunsOnce() {
        approveMain(FileLoader.PRIORITY_NORMAL_UP, 0);
    }

    @Test public void mainGifKeepsPriorityAndZeroCache() {
        message.type = MessageObject.TYPE_GIF;
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_GIF;
        approveMain(FileLoader.PRIORITY_NORMAL_UP, 0);
    }

    @Test public void mainVideoPreservesNormalPriority() {
        message.type = 99;
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_VIDEO;
        approveMain(FileLoader.PRIORITY_NORMAL, 0);
    }

    @Test public void mainEncryptedVideoPreservesEncryptedCache() {
        message.type = 99;
        message.encrypt = true;
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_VIDEO;
        approveMain(FileLoader.PRIORITY_NORMAL, 2);
    }

    @Test public void webDocumentPreservesNormalUpAndZeroCache() {
        message.type = MessageObject.TYPE_TEXT;
        approveMain(FileLoader.PRIORITY_NORMAL_UP, 0);
    }

    @Test public void secretRoundKeepsCacheOne() {
        message.type = MessageObject.TYPE_ROUND_VIDEO;
        message.secret = true;
        chat.isRoundVideo = true;
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_ROUND;
        approveMain(FileLoader.PRIORITY_NORMAL_UP, 1);
    }

    @Test public void encryptedSecretRoundKeepsCacheTwo() {
        message.type = MessageObject.TYPE_ROUND_VIDEO;
        message.secret = true;
        message.encrypt = true;
        chat.isRoundVideo = true;
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_ROUND;
        approveMain(FileLoader.PRIORITY_NORMAL_UP, 2);
    }

    @Test public void mainCancelBackAndRepeatedTapNeverMutateBeforeApproval() {
        chat.didPressButton(true, false);
        AlertDialog first = owner.visible;
        chat.didPressButton(true, false);
        assertSame(first, owner.visible);
        assertEquals(1, owner.dialogShows);
        unchanged();
        first.decline();
        unchanged();
        chat.didPressButton(true, false);
        owner.visible.dismiss();
        unchanged();
        chat.didPressButton(true, false);
        owner.visible.approve();
        loadArgs(FileLoader.PRIORITY_NORMAL_UP, 0);
    }

    @Test public void videoDownloadOverlayIsGuardedButPlayRouteIsNot() {
        message.type = 99;
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_VIDEO;
        chat.drawVideoImageButton = true;
        chat.didPressButton(true, true);
        unchanged();
        owner.visible.approve();
        loadArgs(FileLoader.PRIORITY_NORMAL, 0);
        setup();
        message.type = 99;
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_VIDEO;
        chat.drawVideoImageButton = true;
        chat.didPressButton(true, false);
        assertNull(owner.visible);
        assertEquals(1, chat.delegate.opens);
    }

    @Test public void standaloneAudioDownloadStateTwoIsGuarded() {
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_AUDIO;
        chat.buttonState = 2;
        chat.didPressButton(true, false);
        unchanged();
        owner.visible.approve();
        loadArgs(FileLoader.PRIORITY_NORMAL_UP, 0);
        assertEquals(4, chat.buttonState);
    }

    @Test public void standaloneMusicDownloadStateTwoIsGuarded() {
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_MUSIC;
        chat.buttonState = 2;
        chat.didPressButton(true, false);
        unchanged();
        owner.visible.approve();
        loadArgs(FileLoader.PRIORITY_NORMAL_UP, 0);
    }

    @Test public void miniAudioMusicVideoAndRoundKeepPriorityAndEncryption() {
        for (int type : new int[]{ChatMessageCell.DOCUMENT_ATTACH_TYPE_AUDIO, ChatMessageCell.DOCUMENT_ATTACH_TYPE_MUSIC,
                ChatMessageCell.DOCUMENT_ATTACH_TYPE_VIDEO, ChatMessageCell.DOCUMENT_ATTACH_TYPE_ROUND}) {
            setup();
            chat.documentAttachType = type;
            chat.miniButtonState = 0;
            message.encrypt = true;
            chat.didPressMiniButton(true);
            unchanged();
            assertEquals(0, chat.miniButtonState);
            AlertDialog dialog = owner.visible;
            dialog.approve();
            dialog.approve();
            loadArgs(FileLoader.PRIORITY_NORMAL_UP, 2);
            assertEquals(1, chat.miniButtonState);
            assertTrue(message.putInDownloadsStore);
            assertFalse(message.loadingCancelled);
        }
    }

    @Test public void miniCancelDoesNothingUntilApproval() {
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_VIDEO;
        chat.miniButtonState = 0;
        chat.didPressMiniButton(true);
        owner.visible.decline();
        unchanged();
        assertEquals(0, chat.miniButtonState);
    }

    @Test public void miniDownloadCancelPathDoesNotPrompt() {
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_VIDEO;
        chat.miniButtonState = 1;
        chat.didPressMiniButton(true);
        assertNull(owner.visible);
        assertEquals(0, chat.miniButtonState);
        assertTrue(message.loadingCancelled);
    }

    @Test public void imageReceiverDownloadsWaitForApproval() {
        for (int type : new int[]{ChatMessageCell.DOCUMENT_ATTACH_TYPE_ROUND, ChatMessageCell.DOCUMENT_ATTACH_TYPE_GIF,
                ChatMessageCell.DOCUMENT_ATTACH_TYPE_WALLPAPER}) {
            setup();
            chat.documentAttachType = type;
            chat.isRoundVideo = type == ChatMessageCell.DOCUMENT_ATTACH_TYPE_ROUND;
            message.type = chat.isRoundVideo ? MessageObject.TYPE_ROUND_VIDEO : MessageObject.TYPE_TEXT;
            chat.didPressButton(true, false);
            unchanged();
            owner.visible.approve();
            assertEquals(1, chat.photoImage.images);
            assertEquals(1, chat.buttonState);
            assertTrue(message.putInDownloadsStore);
            assertEquals(0, FileLoader.instances[0].loads);
        }
    }

    @Test public void playbackAudioDoesNotPromptOrHookStreaming() {
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_AUDIO;
        chat.miniButtonState = 0;
        chat.didPressButton(true, false);
        assertNull(owner.visible);
        assertEquals(1, chat.delegate.plays);
        assertEquals(1, FileLoader.instances[0].loads);
    }

    @Test public void transcribedRoundPlaybackStateTwoIsNotGuarded() {
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_ROUND;
        chat.buttonState = 2;
        message.transcription = true;
        chat.didPressButton(true, false);
        assertNull(owner.visible);
        assertEquals(1, chat.delegate.plays);
    }

    @Test public void cachedTranscribedRoundPlaybackStateZeroIsNotGuarded() {
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_ROUND;
        message.transcription = true;
        message.mediaExists = true;
        chat.didPressButton(true, false);
        assertNull(owner.visible);
        assertEquals(1, chat.delegate.plays);
    }

    @Test public void automaticGifStateTwoOnlyStartsAnimationWithoutGuard() {
        chat.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_GIF;
        message.type = MessageObject.TYPE_TEXT;
        chat.buttonState = 2;
        chat.didPressButton(true, false);
        assertNull(owner.visible);
        assertEquals(1, chat.photoImage.starts);
        assertEquals(0, FileLoader.instances[0].loads);
    }

    @Test public void sensitiveRevealStaysBeforeDownloadDecision() {
        message.sensitive = message.spoilers = true;
        chat.didPressButton(true, false);
        unchanged();
        assertNull(owner.visible);
        assertEquals(1, chat.delegate.reveals);
    }

    @Test public void disabledFlagPreservesImmediateActionEvenWithNoActiveOwner() {
        NaConfig.INSTANCE.enabled.bool = false;
        owner.paused = true;
        chat.attached = false;
        chat.didPressButton(true, false);
        loadArgs(FileLoader.PRIORITY_NORMAL_UP, 0);
        assertNull(owner.visible);
    }

    @Test public void disabledSharedRowPreservesImmediateLowPriorityAction() {
        NaConfig.INSTANCE.enabled.bool = false;
        owner.paused = true;
        row.attached = false;
        row.downloadDocument(owner, 0, document, FileLoader.PRIORITY_LOW, 0);
        loadArgs(FileLoader.PRIORITY_LOW, 0);
        assertEquals(1, row.updates);
        assertTrue(message.putInDownloadsStore);
    }

    @Test public void cachedFileBypassesPromptWhenEnabled() throws Exception {
        File file = Files.createTempFile("manual-guard-local", ".bin").toFile();
        try {
            try (RandomAccessFile data = new RandomAccessFile(file, "rw")) { data.setLength(document.size); }
            document.localPath = file.toString();
            chat.didPressButton(true, false);
            assertNull(owner.visible);
            loadArgs(FileLoader.PRIORITY_NORMAL_UP, 0);
        } finally { Files.deleteIfExists(file.toPath()); }
    }

    @Test public void alreadyLoadingDoesNotPrompt() {
        FileLoader.instances[0].loading = true;
        chat.didPressButton(true, false);
        assertNull(owner.visible);
        loadArgs(FileLoader.PRIORITY_NORMAL_UP, 0);
    }

    @Test public void chatApprovalRejectsReboundDeferredDetachedAndChangedActionContexts() {
        Consumer<ChatMessageCell>[] changes = new Consumer[]{
                (Consumer<ChatMessageCell>) (c -> c.currentMessageObject = new MessageObject()),
                (Consumer<ChatMessageCell>) (c -> c.messageObjectToSet = new MessageObject()),
                (Consumer<ChatMessageCell>) (c -> c.attached = false),
                (Consumer<ChatMessageCell>) (c -> c.currentAccount = 1),
                (Consumer<ChatMessageCell>) (c -> message.currentAccount = 1),
                (Consumer<ChatMessageCell>) (c -> message.id++),
                (Consumer<ChatMessageCell>) (c -> message.dialogId++),
                (Consumer<ChatMessageCell>) (c -> c.documentAttach = new TLRPC.Document()),
                (Consumer<ChatMessageCell>) (c -> message.document = new TLRPC.Document()),
                (Consumer<ChatMessageCell>) (c -> c.documentAttachType = ChatMessageCell.DOCUMENT_ATTACH_TYPE_AUDIO),
                (Consumer<ChatMessageCell>) (c -> message.type = MessageObject.TYPE_GIF),
                (Consumer<ChatMessageCell>) (c -> c.isRoundVideo = true),
                (Consumer<ChatMessageCell>) (c -> message.transcription = true),
                (Consumer<ChatMessageCell>) (c -> message.mediaExists = true),
                (Consumer<ChatMessageCell>) (c -> message.encrypt = true),
                (Consumer<ChatMessageCell>) (c -> message.secret = true),
                (Consumer<ChatMessageCell>) (c -> c.buttonState = 2),
                (Consumer<ChatMessageCell>) (c -> c.miniButtonState = 1),
                (Consumer<ChatMessageCell>) (c -> c.drawVideoImageButton = true),
                (Consumer<ChatMessageCell>) (c -> c.delegate = new ChatMessageCell.ChatMessageCellDelegate())};
        for (Consumer<ChatMessageCell> change : changes) {
            setup();
            chat.didPressButton(true, false);
            AlertDialog dialog = owner.visible;
            change.accept(chat);
            dialog.approve();
            unchanged();
        }
    }

    @Test public void sharedRowsWaitAndKeepExactArgumentsOnceApproved() {
        row.downloadDocument(owner, 0, document, FileLoader.PRIORITY_LOW, 0);
        unchanged();
        AlertDialog dialog = owner.visible;
        dialog.approve();
        dialog.approve();
        loadArgs(FileLoader.PRIORITY_LOW, 0);
        assertEquals(1, row.updates);
        assertTrue(message.putInDownloadsStore);
    }

    @Test public void sharedRowCancelAndDuplicateTapHaveNoSideEffects() {
        row.downloadDocument(owner, 0, document, FileLoader.PRIORITY_LOW, 0);
        AlertDialog dialog = owner.visible;
        row.downloadDocument(owner, 0, document, FileLoader.PRIORITY_LOW, 0);
        assertSame(dialog, owner.visible);
        assertEquals(1, owner.dialogShows);
        unchanged();
        dialog.decline();
        unchanged();
    }

    @Test public void sharedApprovalRejectsRecycledDetachedLoadedLoadingAndWrongAccountContexts() {
        Consumer<SharedDocumentCell>[] changes = new Consumer[]{
                (Consumer<SharedDocumentCell>) (c -> c.message = new MessageObject()),
                (Consumer<SharedDocumentCell>) (c -> c.attached = false),
                (Consumer<SharedDocumentCell>) (c -> c.currentAccount = 1),
                (Consumer<SharedDocumentCell>) (c -> message.currentAccount = 1),
                (Consumer<SharedDocumentCell>) (c -> message.id++),
                (Consumer<SharedDocumentCell>) (c -> message.dialogId++),
                (Consumer<SharedDocumentCell>) (c -> message.document = new TLRPC.Document()),
                (Consumer<SharedDocumentCell>) (c -> c.loaded = true),
                (Consumer<SharedDocumentCell>) (c -> c.loading = true)};
        for (Consumer<SharedDocumentCell> change : changes) {
            setup();
            row.downloadDocument(owner, 0, document, FileLoader.PRIORITY_LOW, 0);
            AlertDialog dialog = owner.visible;
            change.accept(row);
            dialog.approve();
            unchanged();
        }
    }

    @Test public void explicitAccountOneIsCapturedForTheRow() {
        owner.account = 1;
        message.currentAccount = 1;
        row.currentAccount = 1;
        row.downloadDocument(owner, 1, document, FileLoader.PRIORITY_LOW, 0);
        unchanged();
        owner.visible.approve();
        assertEquals(0, FileLoader.instances[0].loads);
        assertEquals(1, FileLoader.instances[1].loads);
        assertSame(document, FileLoader.instances[1].document);
        assertSame(message, FileLoader.instances[1].parent);
    }

    @Test public void navigationOrOwnerAccountChangeCancelsApproval() {
        chat.didPressButton(true, false);
        owner.account = 1;
        owner.visible.approve();
        unchanged();
        setup();
        row.downloadDocument(owner, 0, document, FileLoader.PRIORITY_LOW, 0);
        AlertDialog dialog = owner.visible;
        LaunchActivity.last = LaunchActivity.included = new BaseFragment();
        dialog.approve();
        unchanged();
    }
}
