package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.Vector;

import java.util.ArrayList;

/**
 * Resolves Telegram user ids locally first and then online without involving
 * any helper bot. It tries the direct users.getUsers call and then treats the
 * numeric id like a phone number through contacts.resolvePhone.
 */
public final class HihigramUid {
    private HihigramUid() {
    }

    public static long parseUid(String raw) {
        if (raw == null) {
            return 0;
        }
        String value = raw.trim();
        if (value.startsWith("@")) {
            value = value.substring(1);
        }
        if (TextUtils.isEmpty(value) || value.length() > 19) {
            return 0;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return 0;
            }
        }
        try {
            long id = Long.parseLong(value);
            return id > 0 ? id : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean isUid(String raw) {
        return parseUid(raw) > 0;
    }

    /** Resolves a user id and delivers the result on the UI thread (null if not found). */
    public static void resolve(int account, long userId, Utilities.Callback<TLRPC.User> callback) {
        if (callback == null) {
            return;
        }
        if (userId <= 0) {
            callback.run(null);
            return;
        }
        final MessagesController controller = MessagesController.getInstance(account);
        TLRPC.User cached = controller.getUser(userId);
        if (cached != null && !cached.min) {
            callback.run(cached);
            return;
        }
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            TLRPC.User stored = null;
            try {
                stored = storage.getUser(userId);
            } catch (Throwable ignored) {
            }
            final TLRPC.User found = stored;
            AndroidUtilities.runOnUIThread(() -> {
                if (found != null && found.id == userId && !found.min && found.access_hash != 0) {
                    remoteFound(controller, storage, found);
                    callback.run(controller.getUser(userId));
                } else {
                    resolveDirect(account, controller, storage, userId, callback);
                }
            });
        });
    }

    private static void resolveDirect(int account, MessagesController controller, MessagesStorage storage,
                                      long userId, Utilities.Callback<TLRPC.User> callback) {
        TLRPC.TL_users_getUsers req = new TLRPC.TL_users_getUsers();
        TLRPC.TL_inputUser input = new TLRPC.TL_inputUser();
        input.user_id = userId;
        input.access_hash = 0;
        req.id.add(input);
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            TLRPC.User match = extractUser(response, userId);
            if (match != null && match.access_hash != 0) {
                remoteFound(controller, storage, match);
                callback.run(controller.getUser(userId));
                return;
            }
            resolveAsPhone(account, controller, storage, userId, callback);
        }), ConnectionsManager.RequestFlagFailOnServerErrors);
    }

    private static void resolveAsPhone(int account, MessagesController controller, MessagesStorage storage,
                                       long userId, Utilities.Callback<TLRPC.User> callback) {
        TLRPC.TL_contacts_resolvePhone req = new TLRPC.TL_contacts_resolvePhone();
        req.phone = String.valueOf(userId);
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.TL_contacts_resolvedPeer) {
                TLRPC.TL_contacts_resolvedPeer resolved = (TLRPC.TL_contacts_resolvedPeer) response;
                TLRPC.User match = null;
                if (resolved.users != null) {
                    for (TLRPC.User user : resolved.users) {
                        if (user != null && user.id == userId) {
                            match = user;
                            break;
                        }
                    }
                }
                if (match != null) {
                    remoteFound(controller, storage, match);
                    callback.run(controller.getUser(userId));
                    return;
                }
            }
            callback.run(null);
        }), ConnectionsManager.RequestFlagFailOnServerErrors);
    }

    private static TLRPC.User extractUser(Object response, long userId) {
        if (!(response instanceof Vector)) {
            return null;
        }
        Vector vector = (Vector) response;
        return extractUserFromList(vector.objects, userId);
    }

    private static TLRPC.User extractUserFromList(java.util.List<?> objects, long userId) {
        if (objects == null) {
            return null;
        }
        for (Object object : objects) {
            if (object instanceof TLRPC.User) {
                TLRPC.User user = (TLRPC.User) object;
                if (user.id == userId && !user.min) {
                    return user;
                }
            }
        }
        return null;
    }

    private static void remoteFound(MessagesController controller, MessagesStorage storage, TLRPC.User user) {
        ArrayList<TLRPC.User> users = new ArrayList<>();
        users.add(user);
        controller.putUsers(users, false);
        storage.putUsersAndChats(users, null, true, true);
    }
}
