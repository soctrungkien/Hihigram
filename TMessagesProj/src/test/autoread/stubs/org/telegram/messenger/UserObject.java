package org.telegram.messenger;

import org.telegram.tgnet.TLRPC;

public class UserObject {
    public static boolean isDeleted(TLRPC.User user) {
        return user == null || user.deleted;
    }

    public static boolean isReplyUser(TLRPC.User user) {
        return user != null && user.reply;
    }

    public static boolean isAnonymous(TLRPC.User user) {
        return user != null && user.anonymous;
    }

    public static boolean isBotForum(TLRPC.User user) {
        return user != null && user.botForum;
    }
}
