package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-5 + new idea 10 Local-first layer. Every value here is local-only and is
 * never uploaded to Telegram; the UI shows a clear warning that sync between
 * devices is not performed. No server limit or right is actually bypassed.
 */
public final class HihigramLocalFirst {
    private HihigramLocalFirst() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_FIRST_ENABLED, false);
    }

    public static boolean warnSync() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_FIRST_WARN_SYNC, true);
    }

    public static Set<String> pinnedChats() {
        return new LinkedHashSet<>(HihigramPrefs.getCsvSet(HihigramFeatureKeys.LOCAL_PINNED_CHATS));
    }

    public static boolean isLocallyPinned(long dialogId) {
        return dialogId != 0 && isEnabled()
                && pinnedChats().contains(String.valueOf(dialogId));
    }

    public static boolean toggleLocalPin(long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        return HihigramPrefs.toggleCsvMember(HihigramFeatureKeys.LOCAL_PINNED_CHATS, String.valueOf(dialogId));
    }

    public static boolean unlimitedFolders() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_UNLIMITED_FOLDERS, false)
                || HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_FIRST_ENABLED, false);
    }

    public static String folderOrder() {
        return HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_FOLDER_ORDER, "");
    }

    public static String folderTags() {
        return HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_FOLDER_TAGS, "");
    }

    public static String folderTag(int folderId) {
        String raw = folderTags();
        if (TextUtils.isEmpty(raw)) {
            return "";
        }
        for (String part : raw.split("[;\\n]+")) {
            int eq = part.indexOf('=');
            if (eq > 0 && part.substring(0, eq).trim().equals(String.valueOf(folderId))) {
                return part.substring(eq + 1).trim();
            }
        }
        return "";
    }

    public static List<Integer> folderOrderList() {
        List<Integer> result = new ArrayList<>();
        String raw = folderOrder();
        if (TextUtils.isEmpty(raw)) {
            return result;
        }
        for (String part : raw.split("[,;\\s]+")) {
            try {
                result.add(Integer.parseInt(part.trim()));
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    public static Set<String> favedStickers() {
        return new LinkedHashSet<>(HihigramPrefs.getCsvSet(HihigramFeatureKeys.LOCAL_FAVED_STICKERS));
    }

    public static boolean localPremium() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_PREMIUM_OVERRIDE, false);
    }

    public static long localStars() {
        try {
            return Math.max(0, Long.parseLong(
                    HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_STARS_BALANCE, "0").trim()));
        } catch (Exception e) {
            return 0;
        }
    }

    public static String inlineRules() {
        return HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_INLINE_RULES, "");
    }

    /** Exports all local-first settings as a portable JSON document. */
    public static String exportJson() {
        try {
            JSONObject object = new JSONObject();
            object.put("version", 1);
            object.put("enabled", isEnabled());
            object.put("pinnedChats", HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_PINNED_CHATS, ""));
            object.put("unlimitedFolders", HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_UNLIMITED_FOLDERS, false));
            object.put("folderOrder", folderOrder());
            object.put("folderTags", folderTags());
            object.put("favedStickers", HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_FAVED_STICKERS, ""));
            object.put("premium", localPremium());
            object.put("stars", localStars());
            object.put("inlineRules", inlineRules());
            return object.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static boolean importJson(String raw) {
        if (TextUtils.isEmpty(raw)) {
            return false;
        }
        try {
            JSONObject object = new JSONObject(raw.trim());
            HihigramPrefs.setBool(HihigramFeatureKeys.LOCAL_FIRST_ENABLED, object.optBoolean("enabled", isEnabled()));
            HihigramPrefs.setString(HihigramFeatureKeys.LOCAL_PINNED_CHATS, object.optString("pinnedChats", ""));
            HihigramPrefs.setBool(HihigramFeatureKeys.LOCAL_UNLIMITED_FOLDERS, object.optBoolean("unlimitedFolders", false));
            HihigramPrefs.setString(HihigramFeatureKeys.LOCAL_FOLDER_ORDER, object.optString("folderOrder", ""));
            HihigramPrefs.setString(HihigramFeatureKeys.LOCAL_FOLDER_TAGS, object.optString("folderTags", ""));
            HihigramPrefs.setString(HihigramFeatureKeys.LOCAL_FAVED_STICKERS, object.optString("favedStickers", ""));
            HihigramPrefs.setBool(HihigramFeatureKeys.LOCAL_PREMIUM_OVERRIDE, object.optBoolean("premium", false));
            HihigramPrefs.setString(HihigramFeatureKeys.LOCAL_STARS_BALANCE, String.valueOf(object.optLong("stars", 0)));
            HihigramPrefs.setString(HihigramFeatureKeys.LOCAL_INLINE_RULES, object.optString("inlineRules", ""));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
