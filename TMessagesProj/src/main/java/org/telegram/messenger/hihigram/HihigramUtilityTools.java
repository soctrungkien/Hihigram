package org.telegram.messenger.hihigram;

import android.os.Environment;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-11 Utility tools: duplicate file scanner, download retention cleanup,
 * channel batch-leave candidates, security self-check and QuickShare sanitizer.
 */
public final class HihigramUtilityTools {
    private static final long MIN_DUPLICATE_SIZE = 32 * 1024L;
    private HihigramUtilityTools() {
    }

    // ---------------------------------------------------------------
    // Duplicate file scanner
    // ---------------------------------------------------------------

    public static String scanDuplicates() {
        List<File> files = new ArrayList<>();
        collectFiles(Environment.getExternalStorageDirectory(), files, 0);
        Map<Long, List<File>> bySize = new HashMap<>();
        for (File file : files) {
            long size = file.length();
            if (size < MIN_DUPLICATE_SIZE) {
                continue;
            }
            List<File> bucket = bySize.get(size);
            if (bucket == null) {
                bucket = new ArrayList<>();
                bySize.put(size, bucket);
            }
            bucket.add(file);
        }
        JSONArray groups = new JSONArray();
        long wasted = 0;
        for (Map.Entry<Long, List<File>> entry : bySize.entrySet()) {
            if (entry.getValue().size() < 2) {
                continue;
            }
            Map<String, List<File>> byHash = new HashMap<>();
            for (File file : entry.getValue()) {
                String hash = hashFile(file);
                if (hash == null) {
                    continue;
                }
                List<File> same = byHash.get(hash);
                if (same == null) {
                    same = new ArrayList<>();
                    byHash.put(hash, same);
                }
                same.add(file);
            }
            for (List<File> same : byHash.values()) {
                if (same.size() < 2) {
                    continue;
                }
                try {
                    JSONObject group = new JSONObject();
                    group.put("size", entry.getKey());
                    JSONArray paths = new JSONArray();
                    for (File file : same) {
                        paths.put(file.getAbsolutePath());
                    }
                    group.put("files", paths);
                    groups.put(group);
                    wasted += entry.getKey() * (same.size() - 1);
                } catch (Exception ignored) {
                }
            }
        }
        try {
            JSONObject result = new JSONObject();
            result.put("scanned", files.size());
            result.put("groups", groups);
            result.put("wasted", wasted);
            HihigramPrefs.setString(HihigramFeatureKeys.UTIL_LAST_SCAN_RESULT, result.toString());
            return "Scanned " + files.size() + " files, duplicates: " + groups.length()
                    + ", reclaimable: " + formatSize(wasted);
        } catch (Exception e) {
            return "Scan failed: " + e.getMessage();
        }
    }

    private static void collectFiles(File root, List<File> out, int depth) {
        if (root == null || !root.exists() || depth > 6 || out.size() > 4000) {
            return;
        }
        File[] files = root.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                String name = file.getName();
                if (name.startsWith(".") || "Android".equalsIgnoreCase(name)) {
                    continue;
                }
                collectFiles(file, out, depth + 1);
            } else if (file.isFile()) {
                out.add(file);
            }
        }
    }

    private static String hashFile(File file) {
        try (FileInputStream in = new FileInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            byte[] bytes = digest.digest();
            StringBuilder builder = new StringBuilder();
            for (byte b : bytes) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public static String lastScanResult() {
        return HihigramPrefs.getString(HihigramFeatureKeys.UTIL_LAST_SCAN_RESULT, "");
    }

    // ---------------------------------------------------------------
    // Download retention
    // ---------------------------------------------------------------

    public static int retentionDays() {
        try {
            return Math.max(0, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.UTIL_DOWNLOAD_RETENTION_DAYS, "30").trim()));
        } catch (Exception e) {
            return 30;
        }
    }

    /** Cleans old Telegram download files; 0 keeps files forever. */
    public static String cleanupOldDownloads() {
        int days = retentionDays();
        if (days <= 0) {
            return "Retention disabled (0 days)";
        }
        File root = new File(Environment.getExternalStorageDirectory(), "Telegram");
        if (!root.isDirectory()) {
            return "Telegram folder not found";
        }
        String[] dirs = {"Telegram Audio", "Telegram Documents", "Telegram Video", "Telegram Images", "Telegram Files"};
        long cutoff = System.currentTimeMillis() - days * 86400000L;
        long[] freed = new long[]{0};
        int removed = 0;
        for (String name : dirs) {
            File dir = new File(root, name);
            removed += cleanupDir(dir, cutoff, freed);
        }
        HihigramPrefs.setLong(HihigramFeatureKeys.UTIL_LAST_CLEANUP_AT, System.currentTimeMillis());
        return "Removed " + removed + " files (" + formatSize(freed[0]) + ") older than " + days + " days";
    }

    private static int cleanupDir(File dir, long cutoff, long[] freed) {
        if (dir == null || !dir.isDirectory()) {
            return 0;
        }
        int removed = 0;
        File[] files = dir.listFiles();
        if (files == null) {
            return 0;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                removed += cleanupDir(file, cutoff, freed);
            } else if (file.isFile() && file.lastModified() < cutoff) {
                long length = file.length();
                if (file.delete()) {
                    removed++;
                    freed[0] += length;
                }
            }
        }
        return removed;
    }

    // ---------------------------------------------------------------
    // Channel batch leave
    // ---------------------------------------------------------------

    public static List<long[]> channelCandidates(int account) {
        List<long[]> result = new ArrayList<>();
        try {
            MessagesController controller = MessagesController.getInstance(account);
            List<TLRPC.Dialog> dialogs = controller.getDialogs(0);
            for (TLRPC.Dialog dialog : dialogs) {
                if (dialog == null || dialog.id >= 0) {
                    continue;
                }
                TLRPC.Chat chat = controller.getChat(-dialog.id);
                if (chat != null && ChatObject.isChannel(chat) && !chat.creator) {
                    result.add(new long[]{dialog.id, chat.id});
                }
            }
        } catch (Throwable t) {
            FileLog.e("HihigramUtilityTools channelCandidates failed", t);
        }
        return result;
    }

    public static int channelCandidateCount(int account) {
        return channelCandidates(account).size();
    }

    public static String previewChannelCandidates(int account) {
        StringBuilder builder = new StringBuilder();
        MessagesController controller = MessagesController.getInstance(account);
        for (long[] item : channelCandidates(account)) {
            TLRPC.Chat chat = controller.getChat(-item[0]);
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(item[0]).append(" · ").append(chat == null ? "?" : chat.title);
        }
        return builder.length() == 0 ? "No channels to leave" : builder.toString();
    }

    /** Must be invoked on the UI thread. mode=3 leaves the channel in Telegram. */
    public static int leaveChannels(int account, List<Long> dialogIds) {
        int count = 0;
        if (dialogIds == null) {
            return 0;
        }
        MessagesController controller = MessagesController.getInstance(account);
        for (Long id : dialogIds) {
            if (id == null || id >= 0) {
                continue;
            }
            try {
                controller.deleteDialog(id, 3);
                count++;
            } catch (Throwable ignored) {
            }
        }
        return count;
    }

    // ---------------------------------------------------------------
    // Security check
    // ---------------------------------------------------------------

    public static String securityCheck() {
        StringBuilder report = new StringBuilder();
        List<String> issues = new ArrayList<>();
        if (!HihigramPrefs.getBool(HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED, false)) {
            issues.add("- Screenshot protection is off");
        }
        if (!HihigramPrefs.getBool(HihigramFeatureKeys.BIOMETRIC_GATE_ENABLED, false)) {
            issues.add("- Biometric app lock is off");
        }
        if (!tw.nekomimi.nekogram.helpers.PasscodeHelper.isEnabled()) {
            issues.add("- App passcode is not set");
        }
        if (!HihigramPrefs.getBool(HihigramFeatureKeys.VAULT_ENABLED, false)) {
            issues.add("- Encrypted vault is off");
        }
        if (!HihigramPrefs.getBool(HihigramFeatureKeys.LINK_SHIELD_PROXY_GUARD, false)
                && !HihigramPrefs.getBool(HihigramFeatureKeys.LINK_SHIELD_VPN_GUARD, false)) {
            issues.add("- Link proxy/VPN guard is off");
        }
        if (HihigramPrefs.getBool(HihigramFeatureKeys.SYS_HIDE_UPDATE_APP, false)) {
            issues.add("- App update row is hidden (security updates may be missed)");
        }
        report.append("Security self-check: ").append(issues.isEmpty() ? "no obvious issues" : issues.size() + " finding(s)");
        for (String issue : issues) {
            report.append('\n').append(issue);
        }
        report.append("\n\nAll checks are local; nothing is sent anywhere.");
        return report.toString();
    }

    // ---------------------------------------------------------------
    // QuickShare safe path / helpers
    // ---------------------------------------------------------------

    public static boolean quickShareSafePath() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.UTIL_QUICKSHARE_SAFE_PATH, false);
    }

    /** Clean shared text/URLs before passing to the system share sheet. */
    public static String sanitizeSharedText(String raw) {
        if (!quickShareSafePath() || TextUtils.isEmpty(raw)) {
            return raw;
        }
        String trimmed = raw.trim();
        String cleaned = HihigramLinkCleaner.cleanForPaste(trimmed);
        return cleaned == null ? "" : cleaned;
    }

    public static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024L * 1024L) {
            return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }
}
