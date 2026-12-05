package org.telegram.messenger;

import java.util.HashMap;
import java.util.Map;

import org.telegram.tgnet.TLRPC;

/** Read spy with immediate local-unread mutation. No network or delayed read-task machinery. */
public class MessagesController {
    private static final MessagesController[] INSTANCES = {
            new MessagesController(), new MessagesController(), new MessagesController(), new MessagesController()
    };

    public final Map<Long, TLRPC.User> users = new HashMap<>();
    public final Map<Long, TLRPC.Chat> chats = new HashMap<>();
    public final Map<Long, TLRPC.Dialog> dialogs_dict = new HashMap<>();
    public int reads, lastMax, lastNegative, lastCountDiff, lastDate, lastScheduled;
    public long lastDid, lastThread;
    public boolean lastReadNow, lastPopup;
    public Runnable beforeRead;

    public static MessagesController getInstance(int account) {
        return INSTANCES[account];
    }

    public TLRPC.User getUser(long id) {
        return users.get(id);
    }

    public TLRPC.Chat getChat(long id) {
        return chats.get(id);
    }

    public boolean isForum(long id) {
        return id > 0 ? getUser(id) != null && getUser(id).botForum : getChat(-id) != null && getChat(-id).forum;
    }

    public boolean isMonoForum(long id) {
        return id < 0 && getChat(-id) != null && getChat(-id).mono;
    }

    public boolean isCommunity(long id) {
        return id < 0 && getChat(-id) != null && getChat(-id).community;
    }

    public void markDialogAsRead(long did, int max, int negative, int date, boolean popup,
                                 long thread, int diff, boolean now, int scheduled) {
        if (beforeRead != null) {
            beforeRead.run();
        }
        reads++;
        lastDid = did;
        lastMax = max;
        lastNegative = negative;
        lastDate = date;
        lastPopup = popup;
        lastThread = thread;
        lastCountDiff = diff;
        lastReadNow = now;
        lastScheduled = scheduled;
        TLRPC.Dialog dialog = dialogs_dict.get(did);
        if (dialog != null) {
            dialog.unread_count = 0;
            dialog.unread_mark = false;
        }
    }
}
