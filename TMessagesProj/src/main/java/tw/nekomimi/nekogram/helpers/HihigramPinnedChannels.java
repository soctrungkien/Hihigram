package tw.nekomimi.nekogram.helpers;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

/** Local channel shortcuts, deliberately independent of the deletable search history. */
public final class HihigramPinnedChannels {
    public static final int MAX_CHANNELS = 32;

    private HihigramPinnedChannels() {
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("hihigram_pinned_channels", Context.MODE_PRIVATE);
    }

    private static String key(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            return null;
        }
        // Account slots can be reused after logout. Never expose the previous owner's shortcuts.
        UserConfig config = UserConfig.getInstance(account);
        long owner = config.getClientUserId();
        return config.isClientActivated() && owner != 0 ? "channels_" + account + "_" + owner : null;
    }

    public static synchronized ArrayList<Long> getIds(int account) {
        ArrayList<Long> result = new ArrayList<>();
        String key = key(account);
        if (key == null) {
            return result;
        }
        String value = preferences().getString(key, "");
        if (!TextUtils.isEmpty(value)) {
            for (String part : value.split(",")) {
                try {
                    long id = Long.parseLong(part);
                    if (id > 0 && !result.contains(id)) {
                        result.add(id);
                        if (result.size() >= MAX_CHANNELS) {
                            break;
                        }
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore malformed entries rather than breaking the search UI.
                }
            }
        }
        return result;
    }

    public static boolean isChannel(TLRPC.Chat chat) {
        return chat instanceof TLRPC.TL_channel && chat.id > 0 && chat.broadcast && !chat.megagroup
                && !chat.monoforum && !chat.left && !chat.kicked && !chat.deactivated;
    }

    public static synchronized boolean add(int account, TLRPC.Chat chat) {
        String key = key(account);
        if (key == null || !isChannel(chat)) {
            return false;
        }
        ArrayList<Long> ids = getIds(account);
        if (ids.contains(chat.id)) {
            return true;
        }
        if (ids.size() >= MAX_CHANNELS) {
            return false;
        }
        ids.add(chat.id);
        preferences().edit().putString(key, TextUtils.join(",", ids)).apply();
        ArrayList<TLRPC.Chat> chats = new ArrayList<>();
        chats.add(chat);
        MessagesStorage.getInstance(account).putUsersAndChats(null, chats, true, true);
        return true;
    }

    public static synchronized void remove(int account, long chatId) {
        String key = key(account);
        if (key == null) {
            return;
        }
        ArrayList<Long> ids = getIds(account);
        if (ids.remove(chatId)) {
            preferences().edit().putString(key, TextUtils.join(",", ids)).apply();
        }
    }

    public static ArrayList<TLRPC.Chat> getCachedChannels(int account) {
        ArrayList<TLRPC.Chat> result = new ArrayList<>();
        for (long id : getIds(account)) {
            TLRPC.Chat chat = MessagesController.getInstance(account).getChat(id);
            if (isChannel(chat)) {
                result.add(chat);
            }
        }
        return result;
    }

    /** Restore only from Telegram's local database. This never joins or fetches a channel. */
    public static void loadChannels(int account, Runnable onLoaded) {
        if (key(account) == null) {
            return;
        }
        final long owner = UserConfig.getInstance(account).getClientUserId();
        ArrayList<Long> missing = new ArrayList<>();
        for (long id : getIds(account)) {
            if (MessagesController.getInstance(account).getChat(id) == null) {
                missing.add(id);
            }
        }
        if (missing.isEmpty()) {
            return;
        }
        MessagesStorage.getInstance(account).getStorageQueue().postRunnable(() -> {
            ArrayList<TLRPC.Chat> chats = new ArrayList<>();
            try {
                MessagesStorage.getInstance(account).getChatsInternal(TextUtils.join(",", missing), chats);
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> {
                if (!UserConfig.getInstance(account).isClientActivated()
                        || UserConfig.getInstance(account).getClientUserId() != owner) {
                    return;
                }
                MessagesController.getInstance(account).putChats(chats, true);
                if (onLoaded != null) {
                    onLoaded.run();
                }
            });
        });
    }
}
