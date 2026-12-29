package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** P2-4 Chat Remarks: private per-chat notes shown next to the chat title. */
public final class HihigramChatRemarks {
    private HihigramChatRemarks() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.CHAT_REMARKS_ENABLED, false);
    }

    public static String get(long dialogId) {
        if (dialogId == 0) {
            return "";
        }
        try {
            JSONObject map = new JSONObject(HihigramPrefs.getString(HihigramFeatureKeys.CHAT_REMARKS_MAP, "{}"));
            return map.optString(String.valueOf(dialogId), "");
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean set(long dialogId, String remark) {
        if (dialogId == 0) {
            return false;
        }
        try {
            JSONObject map = new JSONObject(HihigramPrefs.getString(HihigramFeatureKeys.CHAT_REMARKS_MAP, "{}"));
            String key = String.valueOf(dialogId);
            if (TextUtils.isEmpty(remark)) {
                map.remove(key);
            } else {
                // Bound local storage; remarks are one line and kept short.
                String trimmed = remark.trim();
                if (trimmed.length() > 120) {
                    trimmed = trimmed.substring(0, 120);
                }
                map.put(key, trimmed);
            }
            HihigramPrefs.setString(HihigramFeatureKeys.CHAT_REMARKS_MAP, map.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean remove(long dialogId) {
        return set(dialogId, "");
    }

    /** Appends the remark in brackets to a chat title, or returns the original title. */
    public static CharSequence decorateTitle(long dialogId, CharSequence original) {
        if (!isEnabled()) {
            return original;
        }
        String remark = get(dialogId);
        if (TextUtils.isEmpty(remark)) {
            return original;
        }
        return original + " · " + remark;
    }

    public static String decorateTitle(long dialogId, String original) {
        if (!isEnabled()) {
            return original;
        }
        String remark = get(dialogId);
        if (TextUtils.isEmpty(remark)) {
            return original;
        }
        return (original == null ? "" : original) + " · " + remark;
    }

    public static List<String[]> entries() {
        List<String[]> result = new ArrayList<>();
        try {
            JSONObject map = new JSONObject(HihigramPrefs.getString(HihigramFeatureKeys.CHAT_REMARKS_MAP, "{}"));
            Iterator<String> keys = map.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                result.add(new String[]{key, map.optString(key, "")});
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    public static String exportJson() {
        return HihigramPrefs.getString(HihigramFeatureKeys.CHAT_REMARKS_MAP, "{}");
    }

    public static boolean importJson(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return false;
        }
        try {
            new JSONObject(raw);
            HihigramPrefs.setString(HihigramFeatureKeys.CHAT_REMARKS_MAP, raw);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
