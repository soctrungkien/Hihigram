package tw.nekomimi.nekogram.stickers;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.util.ArrayList;

/**
 * Uploads prepared sticker files to Telegram and either adds them to an
 * existing set or creates a new one. Mirrors the upload pipeline used by the
 * in-app sticker maker.
 */
public class StickerUploader {

    public static class Media {
        public final File file;
        public final String emoji;
        public final String mime;

        public Media(File file, String emoji, String mime) {
            this.file = file;
            this.emoji = emoji;
            this.mime = mime;
        }
    }

    public interface Callback {
        void onProgress(int done, int total);

        void onFinished(TLRPC.TL_messages_stickerSet lastSet, int added, String error);
    }

    private final int account;
    private final ArrayList<Media> media;
    private final TLRPC.StickerSet target;
    private final String title;
    private final String shortName;
    private final boolean emojis;
    private final Callback callback;
    private final ArrayList<TLRPC.TL_inputStickerSetItem> items = new ArrayList<>();

    private int index;
    private int added;
    private boolean finished;
    private TLRPC.TL_messages_stickerSet lastSet;

    public StickerUploader(int account, ArrayList<Media> media, TLRPC.StickerSet target,
                           String title, String shortName, boolean emojis, Callback callback) {
        this.account = account;
        this.media = media;
        this.target = target;
        this.title = title;
        this.shortName = shortName;
        this.emojis = emojis;
        this.callback = callback;
    }

    public void start() {
        if (media.isEmpty()) {
            finish(null, 0, "empty");
            return;
        }
        next();
    }

    private void next() {
        if (finished) {
            return;
        }
        if (index >= media.size()) {
            if (target == null) {
                createSet();
            } else {
                finish(lastSet, added, null);
            }
            return;
        }
        Media item = media.get(index);
        FileLoader.getInstance(account).uploadFile(item.file.getAbsolutePath(), inputFile -> {
            if (finished) {
                return;
            }
            if (inputFile == null) {
                finish(lastSet, added, "upload failed");
                return;
            }
            uploadMedia(item, inputFile);
        });
    }

    private void uploadMedia(Media mediaItem, TLRPC.InputFile inputFile) {
        TLRPC.TL_messages_uploadMedia req = new TLRPC.TL_messages_uploadMedia();
        req.peer = new TLRPC.TL_inputPeerSelf();
        req.media = new TLRPC.TL_inputMediaUploadedDocument();
        req.media.file = inputFile;
        req.media.mime_type = mediaItem.mime;
        TLRPC.TL_documentAttributeSticker attribute = new TLRPC.TL_documentAttributeSticker();
        attribute.alt = mediaItem.emoji;
        attribute.stickerset = new TLRPC.TL_inputStickerSetEmpty();
        req.media.attributes.add(attribute);
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (finished) {
                return;
            }
            if (response instanceof TLRPC.TL_messageMediaDocument && ((TLRPC.TL_messageMediaDocument) response).document != null) {
                TLRPC.Document document = ((TLRPC.TL_messageMediaDocument) response).document;
                TLRPC.TL_inputStickerSetItem item = MediaDataController.getInputStickerSetItem(document, mediaItem.emoji);
                if (target == null) {
                    items.add(item);
                    advance();
                } else {
                    addToSet(item);
                }
            } else {
                finish(lastSet, added, error != null ? error.text : "upload failed");
            }
        }), ConnectionsManager.RequestFlagFailOnServerErrors);
    }

    private void addToSet(TLRPC.TL_inputStickerSetItem item) {
        TLRPC.TL_stickers_addStickerToSet req = new TLRPC.TL_stickers_addStickerToSet();
        req.stickerset = MediaDataController.getInputStickerSet(target);
        req.sticker = item;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (finished) {
                return;
            }
            if (response instanceof TLRPC.TL_messages_stickerSet) {
                lastSet = (TLRPC.TL_messages_stickerSet) response;
                MediaDataController.getInstance(account).putStickerSet(lastSet);
                added++;
                advance();
            } else {
                finish(lastSet, added, error != null ? error.text : "unknown");
            }
        }));
    }

    private void createSet() {
        TLRPC.TL_stickers_createStickerSet req = new TLRPC.TL_stickers_createStickerSet();
        req.user_id = new TLRPC.TL_inputUserSelf();
        req.title = title;
        req.short_name = shortName;
        req.emojis = emojis;
        req.masks = false;
        req.stickers.addAll(items);
        req.software = "Hihigram";
        req.flags |= 8;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (finished) {
                return;
            }
            if (response instanceof TLRPC.TL_messages_stickerSet) {
                TLRPC.TL_messages_stickerSet set = (TLRPC.TL_messages_stickerSet) response;
                MediaDataController.getInstance(account).putStickerSet(set);
                finish(set, items.size(), null);
            } else {
                finish(null, 0, error != null ? error.text : "unknown");
            }
        }));
    }

    private void advance() {
        index++;
        if (callback != null) {
            callback.onProgress(index, media.size());
        }
        next();
    }

    private void finish(TLRPC.TL_messages_stickerSet set, int count, String error) {
        if (finished) {
            return;
        }
        finished = true;
        if (callback != null) {
            callback.onFinished(set, count, error);
        }
    }

    /** Uploads one file and returns the resulting Telegram document. */
    public static void uploadSingle(int account, Media mediaItem, Utilities.Callback2<TLRPC.Document, String> done) {
        FileLoader.getInstance(account).uploadFile(mediaItem.file.getAbsolutePath(), inputFile -> {
            if (inputFile == null) {
                done.run(null, "upload failed");
                return;
            }
            TLRPC.TL_messages_uploadMedia req = new TLRPC.TL_messages_uploadMedia();
            req.peer = new TLRPC.TL_inputPeerSelf();
            req.media = new TLRPC.TL_inputMediaUploadedDocument();
            req.media.file = inputFile;
            req.media.mime_type = mediaItem.mime;
            TLRPC.TL_documentAttributeSticker attribute = new TLRPC.TL_documentAttributeSticker();
            attribute.alt = mediaItem.emoji;
            attribute.stickerset = new TLRPC.TL_inputStickerSetEmpty();
            req.media.attributes.add(attribute);
            ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                if (response instanceof TLRPC.TL_messageMediaDocument && ((TLRPC.TL_messageMediaDocument) response).document != null) {
                    done.run(((TLRPC.TL_messageMediaDocument) response).document, null);
                } else {
                    done.run(null, error != null ? error.text : "unknown");
                }
            }), ConnectionsManager.RequestFlagFailOnServerErrors);
        });
    }

    public static File copyToTemp(File source) {
        try {
            File out = new File(StickerPackPrefs.tempDir(), "src_" + System.currentTimeMillis() + "_" + Math.abs(source.getAbsolutePath().hashCode()) + "_" + source.getName());
            if (AndroidUtilities.copyFileSafe(source, out)) {
                return out;
            }
            return source;
        } catch (Exception e) {
            return source;
        }
    }
}
