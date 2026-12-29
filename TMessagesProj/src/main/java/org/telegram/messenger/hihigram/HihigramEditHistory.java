package org.telegram.messenger.hihigram;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Local snapshot history for edited messages (P1-1). */
public final class HihigramEditHistory {
    private static final String PREFIX = "HihigramLocalEditHistory_";

    private HihigramEditHistory() {
    }

    private static String key(int account, long dialogId, int messageId) {
        return PREFIX + account + "_" + dialogId + "_" + messageId;
    }

    public static void addSnapshot(int account, long dialogId, int messageId, String text, long date) {
        if (!HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_EDIT_HISTORY, false) || text == null) {
            return;
        }
        try {
            JSONArray array = snapshotsArray(account, dialogId, messageId);
            JSONObject object = new JSONObject();
            object.put("text", text);
            object.put("date", date);
            array.put(object);
            while (array.length() > 20) {
                array.remove(0);
            }
            HihigramPrefs.setString(key(account, dialogId, messageId), array.toString());
        } catch (Exception ignored) {
        }
    }

    private static JSONArray snapshotsArray(int account, long dialogId, int messageId) {
        try {
            String raw = HihigramPrefs.getString(key(account, dialogId, messageId), "");
            return raw == null || raw.isEmpty() ? new JSONArray() : new JSONArray(raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static JSONArray getSnapshots(int account, long dialogId, int messageId) {
        return snapshotsArray(account, dialogId, messageId);
    }

    public static String getLatestSnapshot(int account, long dialogId, int messageId) {
        JSONArray array = snapshotsArray(account, dialogId, messageId);
        if (array.length() == 0) {
            return null;
        }
        JSONObject object = array.optJSONObject(array.length() - 1);
        return object == null ? null : object.optString("text", null);
    }

    public static void clear(int account, long dialogId, int messageId) {
        HihigramPrefs.remove(key(account, dialogId, messageId));
    }

    public static void clearAll(int account) {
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
}
