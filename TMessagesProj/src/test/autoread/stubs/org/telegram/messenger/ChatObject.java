package org.telegram.messenger;

import org.telegram.tgnet.TLRPC;

public class ChatObject {
    public static boolean isInChat(TLRPC.Chat chat) {
        return chat != null && !chat.left && !chat.kicked && !chat.deactivated;
    }

    public static boolean isKickedFromChat(TLRPC.Chat chat) {
        return chat == null || chat.kicked || chat.deactivated;
    }

    public static boolean isChannel(TLRPC.Chat chat) {
        return chat != null && chat.channel;
    }
}
