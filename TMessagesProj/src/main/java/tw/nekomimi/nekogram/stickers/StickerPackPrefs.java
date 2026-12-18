package tw.nekomimi.nekogram.stickers;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.File;

/**
 * Settings and lightweight local cache for the native Sticker Pack Manager
 * (ported from the Sticker Pack Manager plugin by @palas_si).
 */
public final class StickerPackPrefs {

    public static final String PREFS_SETTINGS = "hihigram_sticker_manager";
    public static final String PREFS_CACHE = "hihigram_sticker_manager_cache";

    public static final String KEY_AUTO_EMOJI = "auto_emoji";
    public static final String KEY_DEFAULT_EMOJI = "default_emoji";
    public static final String KEY_PICKER_MODE = "picker_mode";
    public static final String KEY_VIDEO_LONG_MODE = "video_long_mode";
    public static final String KEY_COMMANDS_ENABLED = "enable_commands";
    public static final String KEY_COMMAND_PREFIX = "command_prefix";
    public static final String KEY_RECENT_FIRST = "sort_recent_packs";
    public static final String KEY_SKIP_DUPLICATES = "skip_duplicates";
    public static final String KEY_AUTO_REFRESH = "auto_refresh_cache";
    public static final String KEY_SORT_MODE = "pack_sort_mode";

    private static final String KEY_USED_PREFIX = "used_";
    private static final String KEY_STATS_DOCS = "docs_count";

    public static final int PICKER_TELEGRAM = 0;
    public static final int PICKER_DEVICE = 1;
    public static final int PICKER_FILES = 2;

    public static final int SORT_RECENT = 0;
    public static final int SORT_NAME = 1;
    public static final int SORT_COUNT = 2;

    private StickerPackPrefs() {
    }

    public static SharedPreferences settings() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE);
    }

    public static SharedPreferences cache() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE);
    }

    public static boolean autoEmoji() {
        return settings().getBoolean(KEY_AUTO_EMOJI, true);
    }

    public static void setAutoEmoji(boolean value) {
        settings().edit().putBoolean(KEY_AUTO_EMOJI, value).apply();
    }

    public static String defaultEmoji() {
        String value = settings().getString(KEY_DEFAULT_EMOJI, "\uD83D\uDE42");
        return value == null || value.trim().isEmpty() ? "\uD83D\uDE42" : value.trim();
    }

    public static void setDefaultEmoji(String value) {
        settings().edit().putString(KEY_DEFAULT_EMOJI, value == null || value.trim().isEmpty() ? "\uD83D\uDE42" : value.trim()).apply();
    }

    public static int pickerMode() {
        int value = settings().getInt(KEY_PICKER_MODE, PICKER_TELEGRAM);
        return value == PICKER_DEVICE || value == PICKER_FILES ? value : PICKER_TELEGRAM;
    }

    public static void setPickerMode(int value) {
        settings().edit().putInt(KEY_PICKER_MODE, value).apply();
    }

    public static int videoLongMode() {
        return settings().getInt(KEY_VIDEO_LONG_MODE, 0);
    }

    public static void setVideoLongMode(int value) {
        settings().edit().putInt(KEY_VIDEO_LONG_MODE, value).apply();
    }

    public static boolean commandsEnabled() {
        return settings().getBoolean(KEY_COMMANDS_ENABLED, true);
    }

    public static void setCommandsEnabled(boolean value) {
        settings().edit().putBoolean(KEY_COMMANDS_ENABLED, value).apply();
    }

    public static String commandPrefix() {
        String value = settings().getString(KEY_COMMAND_PREFIX, ".spm");
        return value == null || value.trim().isEmpty() ? ".spm" : value.trim();
    }

    public static void setCommandPrefix(String value) {
        settings().edit().putString(KEY_COMMAND_PREFIX, value == null ? "" : value.trim()).apply();
    }

    public static boolean recentFirst() {
        return settings().getBoolean(KEY_RECENT_FIRST, true);
    }

    public static void setRecentFirst(boolean value) {
        settings().edit().putBoolean(KEY_RECENT_FIRST, value).apply();
    }

    public static boolean skipDuplicates() {
        return settings().getBoolean(KEY_SKIP_DUPLICATES, false);
    }

    public static void setSkipDuplicates(boolean value) {
        settings().edit().putBoolean(KEY_SKIP_DUPLICATES, value).apply();
    }

    public static boolean autoRefreshCache() {
        return settings().getBoolean(KEY_AUTO_REFRESH, true);
    }

    public static void setAutoRefreshCache(boolean value) {
        settings().edit().putBoolean(KEY_AUTO_REFRESH, value).apply();
    }

    public static int sortMode() {
        return settings().getInt(KEY_SORT_MODE, SORT_RECENT);
    }

    public static void setSortMode(int value) {
        settings().edit().putInt(KEY_SORT_MODE, value).apply();
    }

    public static void markPackUsed(long setId) {
        cache().edit().putLong(KEY_USED_PREFIX + setId, System.currentTimeMillis()).apply();
    }

    public static long lastUsed(long setId) {
        return cache().getLong(KEY_USED_PREFIX + setId, 0L);
    }

    public static int recentCount() {
        int count = 0;
        for (String key : cache().getAll().keySet()) {
            if (key.startsWith(KEY_USED_PREFIX)) {
                count++;
            }
        }
        return count;
    }

    public static void noteDocumentCount(int count) {
        cache().edit().putInt(KEY_STATS_DOCS, count).apply();
    }

    public static int documentCount() {
        return cache().getInt(KEY_STATS_DOCS, 0);
    }

    public static File tempDir() {
        File dir = new File(AndroidUtilities.getCacheDir(), "hihigram_stickers");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static long tempFilesSize() {
        long size = 0;
        File[] files = tempDir().listFiles();
        if (files != null) {
            for (File file : files) {
                size += file.length();
            }
        }
        return size;
    }

    public static long cacheSize() {
        return tempFilesSize();
    }

    public static void clearCache() {
        try {
            cache().edit().clear().apply();
            File[] files = tempDir().listFiles();
            if (files != null) {
                for (File file : files) {
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}
