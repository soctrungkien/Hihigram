package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import com.radolyn.ayugram.database.AyuDatabaseMerger;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Migration Hub (new idea 15): config/codec import-export, Ayu DB merge preview,
 * version checks and rollback hooks shared with Sync &amp; Backup Hub.
 */
public final class HihigramMigrationHub {
    public static final String SOURCE_OCTO = "octo";
    public static final String SOURCE_EXTERA = "extera";
    public static final String SOURCE_AYU = "ayu";
    public static final String SOURCE_HIHIGRAM = "hihigram";

    public static final class MergeReport {
        public boolean validFile;
        public boolean hasData;
        public boolean canReplace;
        public long size;
        public String message = "";
    }

    private HihigramMigrationHub() {
    }

    public static String source() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.MIGRATION_SOURCE, SOURCE_HIHIGRAM);
        if (SOURCE_OCTO.equals(value) || SOURCE_EXTERA.equals(value) || SOURCE_AYU.equals(value)) {
            return value;
        }
        return SOURCE_HIHIGRAM;
    }

    public static boolean dryRun() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MIGRATION_DRY_RUN, true);
    }

    public static boolean autoBackupFirst() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MIGRATION_AUTO_BACKUP, true);
    }

    public static String exportBundle() {
        try {
            JSONObject bundle = new JSONObject();
            bundle.put("format", "hihigram-migration-v1");
            bundle.put("source", "hihigram");
            bundle.put("exportedAt", System.currentTimeMillis());
            bundle.put("versionCode", org.telegram.messenger.BuildConfig.VERSION_CODE);
            bundle.put("versionName", org.telegram.messenger.BuildConfig.VERSION_NAME);
            bundle.put("settings", new JSONObject(
                    tw.nekomimi.nekogram.helpers.SettingsBackupHelper.backupSettingsJson(false, 0, true)));
            bundle.put("localFirst", new JSONObject(HihigramLocalFirst.exportJson()));
            bundle.put("linkShield", new JSONObject(HihigramLinkShield.exportRules()));
            bundle.put("remarks", new JSONObject(
                    HihigramPrefs.getString(HihigramFeatureKeys.CHAT_REMARKS_MAP, "{}")));
            bundle.put("vault", HihigramVault.exportJson(-1));
            String raw = bundle.toString();
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_EXPORT, raw);
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "exported " + raw.length() + " chars");
            return raw;
        } catch (Throwable t) {
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "export failed: " + t.getMessage());
            return "";
        }
    }

    public static boolean importBundle(String raw) {
        if (TextUtils.isEmpty(raw)) {
            return false;
        }
        try {
            JSONObject bundle = new JSONObject(raw.trim());
            if (!"hihigram-migration-v1".equals(bundle.optString("format"))) {
                HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "unknown bundle format");
                return false;
            }
            boolean versionOk = checkVersion(bundle);
            if (!versionOk && HihigramPrefs.getBool(HihigramFeatureKeys.MIGRATION_VERSION_CHECK, true)) {
                HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "version check failed");
                return false;
            }
            if (dryRun()) {
                HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT,
                        "dry-run ok: " + bundle.optJSONObject("settings").length() + " setting groups");
                return true;
            }
            if (autoBackupFirst()) {
                HihigramSyncBackup.createSnapshot("pre-migration");
            }
            JSONObject settings = bundle.optJSONObject("settings");
            if (settings != null) {
                tw.nekomimi.nekogram.helpers.SettingsBackupHelper.importSettings(
                        tw.nekomimi.nekogram.utils.GsonUtil.toJsonObject(settings.toString()));
            }
            JSONObject localFirst = bundle.optJSONObject("localFirst");
            if (localFirst != null) {
                HihigramLocalFirst.importJson(localFirst.toString());
            }
            JSONObject shield = bundle.optJSONObject("linkShield");
            if (shield != null) {
                HihigramLinkShield.importRules(shield.toString());
            }
            JSONObject remarks = bundle.optJSONObject("remarks");
            if (remarks != null) {
                HihigramPrefs.setString(HihigramFeatureKeys.CHAT_REMARKS_MAP, remarks.toString());
            }
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "imported");
            return true;
        } catch (Throwable t) {
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "import failed: " + t.getMessage());
            return false;
        }
    }

    private static boolean checkVersion(JSONObject bundle) {
        long incoming = bundle.optLong("versionCode", 0);
        long current = org.telegram.messenger.BuildConfig.VERSION_CODE;
        return incoming == 0 || incoming <= current;
    }

    public static boolean rollbackLastMigration() {
        boolean ok = HihigramSyncBackup.restoreLatestSnapshot();
        HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT,
                ok ? "rolled back to latest snapshot" : "rollback failed: no snapshot");
        return ok;
    }

    public static MergeReport inspectAyuDb(String path) {
        MergeReport report = new MergeReport();
        if (TextUtils.isEmpty(path)) {
            report.message = "No path";
            return report;
        }
        File file = new File(path.trim());
        report.validFile = file.isFile();
        report.size = file.length();
        if (!report.validFile) {
            report.message = "File not found";
            return report;
        }
        try {
            report.hasData = AyuDatabaseMerger.hasMergeableData(file);
            report.canReplace = AyuDatabaseMerger.canReplaceWith(file);
            report.message = "size=" + report.size + " hasData=" + report.hasData
                    + " canReplace=" + report.canReplace;
        } catch (Throwable t) {
            report.message = "inspect failed: " + t.getMessage();
        }
        return report;
    }

    public static int mergeAyuDb(String path) {
        File file = new File(path.trim());
        if (!file.isFile()) {
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "Ayu DB not found");
            return -1;
        }
        if (dryRun()) {
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT,
                    "dry-run: " + inspectAyuDb(path).message);
            return 0;
        }
        try {
            if (autoBackupFirst()) {
                HihigramSyncBackup.createSnapshot("pre-ayu-merge");
                org.json.JSONArray versions = HihigramSyncBackup.versions();
                String rollbackState = versions.toString();
                HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_ROLLBACK, rollbackState);
            }
            int merged = AyuDatabaseMerger.merge(file, (current, total) -> {
            });
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "merged " + merged + " rows");
            return merged;
        } catch (Throwable t) {
            HihigramPrefs.setString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "merge failed: " + t.getMessage());
            return -1;
        }
    }

    /** Candidate paths for an Ayu DB import, newest first. */
    public static List<String> suggestedAyuPaths() {
        List<String> result = new ArrayList<>();
        if (android.os.Environment.getExternalStorageDirectory() != null) {
            File downloads = new File(android.os.Environment.getExternalStorageDirectory(), "Download");
            if (downloads.isDirectory()) {
                File[] files = downloads.listFiles();
                if (files != null) {
                    for (File f : files) {
                        String name = f.getName().toLowerCase(java.util.Locale.ROOT);
                        if (name.endsWith(".db") || name.endsWith(".sqlite") || name.endsWith(".ayu")) {
                            result.add(f.getAbsolutePath());
                        }
                    }
                }
            }
        }
        return result;
    }
}
