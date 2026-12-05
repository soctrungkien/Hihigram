package org.telegram.messenger;

import org.telegram.tgnet.TLRPC;

public class MessageObject {
    public static final int TYPE_PHOTO = 1, TYPE_EXTENDED_MEDIA_PREVIEW = 2, TYPE_GIF = 3,
            TYPE_FILE = 4, TYPE_TEXT = 5, TYPE_STORY = 6, TYPE_ROUND_VIDEO = 7;
    public int currentAccount, id = 17, type = TYPE_FILE, gifState;
    public long dialogId = 42, loadedFileSize;
    public TLRPC.Document document;
    public TLRPC.Message messageOwner = new TLRPC.Message();
    public boolean encrypt, secret, mediaExists, transcription, putInDownloadsStore, loadingCancelled = true,
            sensitive, spoilers, blurred, isMediaSpoilersRevealed, sticker, sending, editing, out, sendError;

    public int getId() { return id; }
    public long getDialogId() { return dialogId; }
    public boolean shouldEncryptPhotoOrVideo() { return encrypt; }
    public boolean isSecretMedia() { return secret; }
    public boolean isVoiceTranscriptionOpen() { return transcription; }
    public TLRPC.Document getDocument() { return document; }
    public boolean isSensitive() { return sensitive; }
    public boolean hasMediaSpoilers() { return spoilers; }
    public boolean needDrawBluredPreview() { return blurred; }
    public boolean isAnyKindOfSticker() { return sticker; }
    public boolean isOut() { return out; }
    public boolean isSending() { return sending; }
    public boolean isEditing() { return editing; }
    public boolean isSendError() { return sendError; }
    public boolean isRoundVideo() { return type == TYPE_ROUND_VIDEO; }
    public static boolean isVoiceDocument(TLRPC.Document document) { return document.voice; }
    public static boolean isVideoDocument(TLRPC.Document document) { return document.video; }
    public static boolean isRoundVideoDocument(TLRPC.Document document) { return document.round; }
}
