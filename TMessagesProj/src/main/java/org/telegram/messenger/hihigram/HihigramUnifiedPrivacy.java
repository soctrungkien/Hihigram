package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.UserConfig;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Unified Privacy Center (new idea 1): one preset surface combining hidden/locked
 * chats, encrypted vault, biometric gates, FLAG_SECURE, passcode/panic and ghost mode.
 */
public final class HihigramUnifiedPrivacy {
    public static final String PRESET_BALANCED = "balanced";
    public static final String PRESET_MAXIMUM = "maximum";
    public static final String PRESET_CUSTOM = "custom";

    private HihigramUnifiedPrivacy() {
    }

    public static String getPreset() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.PRIVACY_PRESET, PRESET_CUSTOM);
        if (PRESET_BALANCED.equals(value) || PRESET_MAXIMUM.equals(value)) {
            return value;
        }
        return PRESET_CUSTOM;
    }

    /** Applies the balanced preset; every switch stays individually editable afterwards. */
    public static void applyBalanced() {
        HihigramPrefs.setString(HihigramFeatureKeys.PRIVACY_PRESET, PRESET_BALANCED);
        HihigramPrefs.setBool(HihigramFeatureKeys.BIOMETRIC_GATE_ENABLED, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.BIOMETRIC_FOR_SETTINGS, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.BIOMETRIC_FOR_ARCHIVE, false);
        HihigramPrefs.setBool(HihigramFeatureKeys.BIOMETRIC_FOR_SECRET_CHATS, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.BIOMETRIC_FOR_CALLS_LOG, false);
        HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_CHATS, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_SETTINGS, false);
        HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_MEDIA, false);
        HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_ALL, false);
        HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_ARCHIVE_FROM_CHATS, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.FORCE_HIDE_LOCK_SCREEN_POPUP, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.ASK_PIN_BEFORE_DELETE, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.VAULT_ENABLED, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.VAULT_CAPTURE_DELETED, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.VAULT_CAPTURE_EDITED, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.VAULT_CAPTURE_MEDIA, false);
        HihigramPrefs.setBool(HihigramFeatureKeys.VAULT_LOCK_ON_OPEN, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.PRIVACY_BIOMETRIC_UNLOCK, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.PRIVACY_PASSPHRASE_VAULT, false);
        HihigramPrefs.setBool(HihigramFeatureKeys.PRIVACY_GHOST_LINK, false);
        HihigramPrefs.setBool(HihigramFeatureKeys.PRIVACY_SCREENSHOT_GUARD, true);
        HihigramPrefs.setString(HihigramFeatureKeys.PRIVACY_APP_LOCK_TIMEOUT, "5");
    }

    /** Maximum preset: all current privacy protections on, including media/settings screen guards. */
    public static void applyMaximum() {
        applyBalanced();
        HihigramPrefs.setString(HihigramFeatureKeys.PRIVACY_PRESET, PRESET_MAXIMUM);
        HihigramPrefs.setBool(HihigramFeatureKeys.BIOMETRIC_FOR_ARCHIVE, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.BIOMETRIC_FOR_CALLS_LOG, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_SETTINGS, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_MEDIA, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_ALL, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.VAULT_CAPTURE_MEDIA, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.PRIVACY_PASSPHRASE_VAULT, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.PRIVACY_GHOST_LINK, true);
        HihigramPrefs.setBool(HihigramFeatureKeys.PRIVACY_SCREENSHOT_GUARD, true);
        HihigramPrefs.setString(HihigramFeatureKeys.PRIVACY_APP_LOCK_TIMEOUT, "0");
    }

    public static boolean biometricUnlock() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PRIVACY_BIOMETRIC_UNLOCK, false);
    }

    public static boolean passphraseVault() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PRIVACY_PASSPHRASE_VAULT, false);
    }

    public static boolean portableBackupEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PRIVACY_PORTABLE_BACKUP, true);
    }

    public static boolean ghostLinked() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PRIVACY_GHOST_LINK, false);
    }

    public static boolean screenshotGuard() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PRIVACY_SCREENSHOT_GUARD, false);
    }

    public static int appLockTimeoutMinutes() {
        try {
            return Math.max(0, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.PRIVACY_APP_LOCK_TIMEOUT, "5").trim()));
        } catch (Exception e) {
            return 5;
        }
    }

    /** Applies ghost mode to the existing Ayu/Neko ghost toggle when linked. */
    public static void applyGhostLink() {
        boolean linked = ghostLinked();
        tw.nekomimi.nekogram.NekoConfig.setGhostMode(linked);
    }

    public static String exportPortableBackup(String passphrase) {
        if (TextUtils.isEmpty(passphrase)) {
            return "";
        }
        String vault = HihigramVault.exportPortable(passphrase);
        try {
            org.json.JSONObject object = new org.json.JSONObject();
            object.put("format", "hihigram-privacy-backup-v1");
            object.put("preset", getPreset());
            object.put("createdAt", System.currentTimeMillis());
            object.put("hiddenChats", HihigramPrivacyCenter.getHiddenChats().toString());
            object.put("lockedChats", HihigramPrivacyCenter.getLockedChats().toString());
            object.put("vault", vault);
            return object.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean importPortableBackup(String payload, String passphrase) {
        if (TextUtils.isEmpty(payload) || TextUtils.isEmpty(passphrase)) {
            return false;
        }
        try {
            org.json.JSONObject object = new org.json.JSONObject(payload.trim());
            if (!"hihigram-privacy-backup-v1".equals(object.optString("format"))) {
                return false;
            }
            String vault = object.optString("vault", "");
            boolean vaultOk = TextUtils.isEmpty(vault) || HihigramVault.importPortable(vault, passphrase);
            return vaultOk;
        } catch (Exception e) {
            return false;
        }
    }

    public static String statusSummary() {
        int enabled = 0;
        String[] keys = {
                HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED,
                HihigramFeatureKeys.BIOMETRIC_GATE_ENABLED,
                HihigramFeatureKeys.FORCE_HIDE_LOCK_SCREEN_POPUP,
                HihigramFeatureKeys.HIDE_ARCHIVE_FROM_CHATS,
                HihigramFeatureKeys.ASK_PIN_BEFORE_DELETE,
                HihigramFeatureKeys.VAULT_ENABLED,
                HihigramFeatureKeys.PRIVACY_GHOST_LINK,
                HihigramFeatureKeys.PRIVACY_SCREENSHOT_GUARD
        };
        for (String key : keys) {
            if (HihigramPrefs.getBool(key, false)) {
                enabled++;
            }
        }
        return enabled + "/" + keys.length;
    }
}
