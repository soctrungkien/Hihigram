package org.telegram.messenger.hihigram;

import android.content.Context;
import android.text.TextUtils;

import org.telegram.messenger.ApplicationLoader;

import java.io.File;
import java.util.Locale;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Admin shortcuts, inline bot rules and external sticker cache (P1-6). */
public final class HihigramAdminTools {
    private HihigramAdminTools() {
    }

    public static boolean deleteMessagesOnMemberRemove() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.DELETE_MESSAGES_ON_MEMBER_REMOVE, false);
    }

    public static boolean quickAdminShortcuts() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.QUICK_ADMIN_SHORTCUTS, false);
    }

    public static boolean inlineRulesEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.INLINE_BOT_RULES_ENABLED, false);
    }

    public static boolean externalStickerCacheEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.EXTERNAL_STICKER_CACHE_ENABLED, false);
    }

    public static int externalStickerCacheSizeMb() {
        int value = HihigramPrefs.getInt(HihigramFeatureKeys.EXTERNAL_STICKER_CACHE_SIZE_MB, 200);
        return Math.max(16, Math.min(2048, value));
    }

    private static String normalizeBot(String username) {
        if (username == null) {
            return "";
        }
        String value = username.trim().toLowerCase(Locale.ROOT);
        while (value.startsWith("@")) {
            value = value.substring(1);
        }
        if (value.endsWith("bot") && value.length() > 3) {
            value = value.substring(0, value.length() - 3);
        }
        return value;
    }

    private static Set<String> normalizeSet(String raw) {
        Set<String> result = new java.util.LinkedHashSet<>();
        if (TextUtils.isEmpty(raw)) {
            return result;
        }
        for (String line : raw.split("[,\\r\\n;]+")) {
            String normalized = normalizeBot(line);
            if (!normalized.isEmpty()) {
                result.add(normalized);
            }
        }
        return result;
    }

    public static boolean isInlineBotAllowed(String username) {
        if (!inlineRulesEnabled()) {
            return true;
        }
        String bot = normalizeBot(username);
        if (bot.isEmpty()) {
            return true;
        }
        Set<String> blocked = normalizeSet(HihigramPrefs.getString(HihigramFeatureKeys.INLINE_BOT_BLOCK_LIST, ""));
        if (blocked.contains(bot)) {
            return false;
        }
        Set<String> allowed = normalizeSet(HihigramPrefs.getString(HihigramFeatureKeys.INLINE_BOT_ALLOW_LIST, ""));
        return allowed.isEmpty() || allowed.contains(bot);
    }

    public static File stickerCacheDir() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) {
            return null;
        }
        File dir = new File(context.getCacheDir(), "hihigram_sticker_cache");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static long stickerCacheSizeBytes() {
        return sizeOf(stickerCacheDir());
    }

    private static long sizeOf(File file) {
        if (file == null || !file.exists()) {
            return 0L;
        }
        if (file.isFile()) {
            return file.length();
        }
        long total = 0L;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                total += sizeOf(child);
            }
        }
        return total;
    }

    public static long trimStickerCache() {
        File dir = stickerCacheDir();
        if (dir == null) {
            return 0L;
        }
        long maxBytes = externalStickerCacheSizeMb() * 1024L * 1024L;
        File[] children = dir.listFiles();
        if (children == null || sizeOf(dir) <= maxBytes) {
            return 0L;
        }
        java.util.Arrays.sort(children, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        long removed = 0L;
        for (File child : children) {
            if (sizeOf(dir) <= maxBytes) {
                break;
            }
            long size = sizeOf(child);
            deleteRecursive(child);
            removed += size;
        }
        return removed;
    }

    public static void clearStickerCache() {
        deleteRecursive(stickerCacheDir());
    }

    private static void deleteRecursive(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
