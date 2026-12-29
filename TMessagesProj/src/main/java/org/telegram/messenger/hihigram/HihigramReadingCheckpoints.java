package org.telegram.messenger.hihigram;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Per-chat reading checkpoints stored next to bookmarks in nkmrcfg. */
public final class HihigramReadingCheckpoints {
    private static final String PREFIX = "HihigramReadingCheckpoint_";

    public static final class Checkpoint {
        public final long dialogId;
        public final int messageId;
        public final long date;
        public final String title;

        Checkpoint(long dialogId, int messageId, long date, String title) {
            this.dialogId = dialogId;
            this.messageId = messageId;
            this.date = date;
            this.title = title == null ? "" : title;
        }

        public long getDialogId() {
            return dialogId;
        }

        public int getMessageId() {
            return messageId;
        }

        public long getDate() {
            return date;
        }

        public String getTitle() {
            return title;
        }
    }

    private HihigramReadingCheckpoints() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.READING_CHECKPOINTS_ENABLED, true);
    }

    public static boolean shouldPromptResume() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.READING_CHECKPOINT_PROMPT, true);
    }

    private static String key(int account, long dialogId) {
        return PREFIX + account + "_" + dialogId;
    }

    public static void save(int account, long dialogId, int messageId, long date, String title) {
        if (!isEnabled() || dialogId == 0 || messageId <= 0) {
            return;
        }
        String safeTitle = title == null ? "" : title.replace('\n', ' ').replace('|', ' ').trim();
        if (safeTitle.length() > 160) {
            safeTitle = safeTitle.substring(0, 160);
        }
        HihigramPrefs.setString(key(account, dialogId), messageId + "|" + date + "|" + safeTitle);
    }

    public static void saveCheckpoint(int account, long dialogId, int messageId, long date, String title) {
        save(account, dialogId, messageId, date, title);
    }

    public static Checkpoint get(int account, long dialogId) {
        String raw = HihigramPrefs.getString(key(account, dialogId), null);
        return parse(dialogId, raw);
    }

    public static Checkpoint getCheckpoint(int account, long dialogId) {
        return get(account, dialogId);
    }

    private static Checkpoint parse(long dialogId, String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        String[] parts = raw.split("\\|", 3);
        try {
            int messageId = Integer.parseInt(parts[0]);
            long date = parts.length > 1 ? Long.parseLong(parts[1]) : 0L;
            String title = parts.length > 2 ? parts[2] : "";
            if (messageId > 0) {
                return new Checkpoint(dialogId, messageId, date, title);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static List<Checkpoint> getAll(int account) {
        List<Checkpoint> result = new ArrayList<>();
        SharedPreferences prefs = HihigramPrefs.get();
        if (prefs == null) {
            return result;
        }
        String prefix = PREFIX + account + "_";
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (!entry.getKey().startsWith(prefix)) {
                continue;
            }
            try {
                long dialogId = Long.parseLong(entry.getKey().substring(prefix.length()));
                Checkpoint checkpoint = parse(dialogId, String.valueOf(entry.getValue()));
                if (checkpoint != null) {
                    result.add(checkpoint);
                }
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    public static List<Checkpoint> getAllCheckpoints(int account) {
        return getAll(account);
    }

    public static List<Checkpoint> getCheckpoints(int account) {
        return getAll(account);
    }

    public static boolean hasCheckpoint(int account, long dialogId) {
        return get(account, dialogId) != null;
    }

    public static int count(int account) {
        return getAll(account).size();
    }

    public static String formatLabel(Checkpoint checkpoint) {
        if (checkpoint == null) {
            return "";
        }
        return checkpoint.title.isEmpty() ? String.valueOf(checkpoint.dialogId) : checkpoint.title;
    }

    public static String formatLabel(int account, long dialogId) {
        return formatLabel(get(account, dialogId));
    }

    public static void remove(int account, long dialogId) {
        HihigramPrefs.remove(key(account, dialogId));
    }

    public static void removeCheckpoint(int account, long dialogId) {
        remove(account, dialogId);
    }

    public static void clear(int account) {
        SharedPreferences prefs = HihigramPrefs.get();
        if (prefs == null) {
            return;
        }
        String prefix = PREFIX + account + "_";
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(prefix)) {
                editor.remove(key);
            }
        }
        editor.apply();
    }

    public static void clearAll(int account) {
        clear(account);
    }
}
