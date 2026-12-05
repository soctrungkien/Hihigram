package org.telegram.messenger;

import org.telegram.tgnet.TLRPC;

public class DialogObject {
    public static boolean isUserDialog(long id) {
        return !isEncryptedDialog(id) && !isFolderDialogId(id) && id > 0;
    }

    public static boolean isEncryptedDialog(long id) {
        return (id & 0x4000000000000000L) != 0 && (id & 0x8000000000000000L) == 0;
    }

    public static boolean isFolderDialogId(long id) {
        return (id & 0x2000000000000000L) != 0 && (id & 0x8000000000000000L) == 0;
    }

    public static long getPeerDialogId(TLRPC.Peer peer) {
        if (peer == null) {
            return 0;
        }
        return peer.user_id != 0 ? peer.user_id : peer.chat_id != 0 ? -peer.chat_id : -peer.channel_id;
    }
}
