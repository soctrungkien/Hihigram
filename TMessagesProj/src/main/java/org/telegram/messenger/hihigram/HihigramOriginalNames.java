package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.tgnet.TLRPC;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Remembers the profile name a user had before being saved as a contact, so
 * the client can show that original name again and restore it from the edit
 * contact screen. Names are stored locally per user id; only the first
 * observed non-contact name is kept.
 */
public final class HihigramOriginalNames {
    private static final int MAX_ENTRIES = 4000;

    private static JSONObject map;
    private static boolean loaded;

    private HihigramOriginalNames() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.ORIGINAL_NAMES_ENABLED, false);
    }

    private static synchronized JSONObject map() {
        if (!loaded) {
            loaded = true;
            try {
                String raw = HihigramPrefs.getString(HihigramFeatureKeys.ORIGINAL_NAMES_MAP, "{}");
                map = new JSONObject(raw == null || raw.trim().isEmpty() ? "{}" : raw);
            } catch (Exception e) {
                map = new JSONObject();
            }
        }
        return map;
    }

    /** Stores the name when the user is not a contact yet. Already saved names are never overwritten. */
    public static void remember(TLRPC.User user) {
        if (user == null || user.id <= 0 || user.min || user.deleted || user.contact || user.id == 777000L) {
            return;
        }
        String first = user.first_name == null ? "" : user.first_name;
        String last = user.last_name == null ? "" : user.last_name;
        if (TextUtils.isEmpty(first) && TextUtils.isEmpty(last)) {
            return;
        }
        remember(user.id, first, last);
    }

    public static void remember(long userId, String first, String last) {
        if (userId <= 0) {
            return;
        }
        first = first == null ? "" : first;
        last = last == null ? "" : last;
        if (TextUtils.isEmpty(first) && TextUtils.isEmpty(last)) {
            return;
        }
        boolean changed = false;
        synchronized (HihigramOriginalNames.class) {
            JSONObject map = map();
            String key = String.valueOf(userId);
            if (map.has(key)) {
                return;
            }
            try {
                JSONArray array = new JSONArray();
                array.put(first);
                array.put(last);
                map.put(key, array);
                changed = true;
            } catch (Exception ignored) {
                return;
            }
            if (map.length() > MAX_ENTRIES) {
                try {
                    java.util.Iterator<String> keys = map.keys();
                    while (keys.hasNext() && map.length() > MAX_ENTRIES) {
                        map.remove(keys.next());
                    }
                } catch (Exception ignored) {
                }
            }
        }
        if (changed) {
            persist();
        }
    }

    private static synchronized void persist() {
        try {
            HihigramPrefs.setString(HihigramFeatureKeys.ORIGINAL_NAMES_MAP, map().toString());
        } catch (Exception ignored) {
        }
    }

    public static boolean hasOriginal(long userId) {
        return get(userId) != null;
    }

    /** Returns {first_name, last_name}, or null when no original name was saved. */
    public static String[] get(long userId) {
        if (userId <= 0) {
            return null;
        }
        synchronized (HihigramOriginalNames.class) {
            JSONObject map = map();
            JSONArray array = map.optJSONArray(String.valueOf(userId));
            if (array == null || array.length() < 2) {
                return null;
            }
            String first = array.optString(0, "");
            String last = array.optString(1, "");
            if (TextUtils.isEmpty(first) && TextUtils.isEmpty(last)) {
                return null;
            }
            return new String[]{first, last};
        }
    }

    /** Returns {first, last} when the "show original names" toggle is enabled and a name exists. */
    public static String[] active(TLRPC.User user) {
        if (user == null || !isEnabled()) {
            return null;
        }
        return get(user.id);
    }

    /** Original first name when the "show original names" toggle is enabled, otherwise null. */
    public static String activeFirst(TLRPC.User user) {
        if (user == null || !isEnabled()) {
            return null;
        }
        String[] original = get(user.id);
        return original == null ? null : original[0];
    }

    public static String activeLast(TLRPC.User user) {
        if (user == null || !isEnabled()) {
            return null;
        }
        String[] original = get(user.id);
        return original == null ? null : original[1];
    }

    public static void clear() {
        synchronized (HihigramOriginalNames.class) {
            map = new JSONObject();
            loaded = true;
        }
        persist();
    }
}
