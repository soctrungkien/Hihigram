package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import java.util.LinkedHashMap;
import java.util.Map;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** P1-8 custom wallpaper and per-chat override storage. */
public final class HihigramWallpaperManager {
    private static final String PER_CHAT_PREFIX = "HihigramChatWallpaper_";

    private HihigramWallpaperManager() {
    }

    public static boolean perChatEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PER_CHAT_WALLPAPER_ENABLED, false);
    }

    public static boolean isPerChatEnabled() {
        return perChatEnabled();
    }

    public static String customImageUri() {
        return HihigramPrefs.getString(HihigramFeatureKeys.CUSTOM_WALLPAPER_URI, "");
    }

    public static void setCustomImageUri(String uri) {
        HihigramPrefs.setString(HihigramFeatureKeys.CUSTOM_WALLPAPER_URI, uri == null ? "" : uri);
    }

    public static String customVideoUri() {
        return HihigramPrefs.getString(HihigramFeatureKeys.CUSTOM_WALLPAPER_VIDEO_URI, "");
    }

    public static void setCustomVideoUri(String uri) {
        HihigramPrefs.setString(HihigramFeatureKeys.CUSTOM_WALLPAPER_VIDEO_URI, uri == null ? "" : uri);
    }

    public static String getGlobalImageUri() {
        return customImageUri();
    }

    public static String getGlobalVideoUri() {
        return customVideoUri();
    }

    public static int customDim() {
        return Math.max(0, Math.min(100, HihigramPrefs.getInt(HihigramFeatureKeys.CUSTOM_WALLPAPER_DIM, 0)));
    }

    public static void setCustomDim(int percent) {
        HihigramPrefs.setInt(HihigramFeatureKeys.CUSTOM_WALLPAPER_DIM, Math.max(0, Math.min(100, percent)));
    }

    public static int getDimPercent() {
        return customDim();
    }

    public static String customSavedMessagesChat() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.SAVED_MESSAGES_CUSTOM_CHAT, "");
        return value == null ? "" : value.trim();
    }

    public static void setCustomSavedMessagesChat(String value) {
        HihigramPrefs.setString(HihigramFeatureKeys.SAVED_MESSAGES_CUSTOM_CHAT, value == null ? "" : value.trim());
    }

    /** Returns the numeric chat id stored for Saved Messages, or 0 when empty/non-numeric. */
    public static long getSavedMessagesChatId() {
        String value = customSavedMessagesChat();
        if (TextUtils.isEmpty(value)) {
            return 0;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public static void setSavedMessagesChatId(long dialogId) {
        setCustomSavedMessagesChat(dialogId == 0 ? "" : String.valueOf(dialogId));
    }

    public static String getPerChatUri(long dialogId) {
        if (!perChatEnabled() || dialogId == 0) {
            return "";
        }
        return HihigramPrefs.getString(PER_CHAT_PREFIX + dialogId, "");
    }

    public static String getChatWallpaperUri(long dialogId) {
        return getPerChatUri(dialogId);
    }

    public static void setPerChatUri(long dialogId, String uri) {
        if (dialogId == 0) {
            return;
        }
        HihigramPrefs.setString(PER_CHAT_PREFIX + dialogId, uri == null ? "" : uri);
    }

    public static void setChatWallpaperUri(long dialogId, String uri) {
        setPerChatUri(dialogId, uri);
    }

    public static void clearPerChat(long dialogId) {
        if (dialogId == 0) {
            return;
        }
        HihigramPrefs.remove(PER_CHAT_PREFIX + dialogId);
    }

    public static Map<Long, String> getAllPerChat() {
        Map<Long, String> result = new LinkedHashMap<>();
        if (!perChatEnabled()) {
            return result;
        }
        android.content.SharedPreferences prefs = HihigramPrefs.get();
        if (prefs == null) {
            return result;
        }
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (!entry.getKey().startsWith(PER_CHAT_PREFIX)) {
                continue;
            }
            try {
                long id = Long.parseLong(entry.getKey().substring(PER_CHAT_PREFIX.length()));
                String value = String.valueOf(entry.getValue());
                if (!TextUtils.isEmpty(value)) {
                    result.put(id, value);
                }
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    public static void clearPerChat() {
        android.content.SharedPreferences prefs = HihigramPrefs.get();
        if (prefs == null) {
            return;
        }
        android.content.SharedPreferences.Editor editor = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(PER_CHAT_PREFIX)) {
                editor.remove(key);
            }
        }
        editor.apply();
    }
}
