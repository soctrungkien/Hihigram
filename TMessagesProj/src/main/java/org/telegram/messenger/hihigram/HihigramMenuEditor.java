package org.telegram.messenger.hihigram;

import org.json.JSONObject;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Hidden-menu storage and lightweight JSON import/export for P0-2. */
public final class HihigramMenuEditor {
    public static final String CATEGORY_CHAT_ACTION = "chat_action";
    public static final String CATEGORY_MESSAGE = "message";
    public static final String CATEGORY_MEDIA_VIEWER = "media_viewer";
    public static final String CATEGORY_DIALOG = "dialog";

    private HihigramMenuEditor() {
    }

    private static String prefKey(String category) {
        switch (category) {
            case CATEGORY_CHAT_ACTION:
                return HihigramFeatureKeys.HIDDEN_CHAT_ACTION_ITEMS;
            case CATEGORY_MESSAGE:
                return HihigramFeatureKeys.HIDDEN_MESSAGE_MENU_ITEMS;
            case CATEGORY_MEDIA_VIEWER:
                return HihigramFeatureKeys.HIDDEN_MEDIA_VIEWER_ITEMS;
            case CATEGORY_DIALOG:
                return HihigramFeatureKeys.HIDDEN_DIALOG_MENU_ITEMS;
            default:
                return null;
        }
    }

    public static boolean isCompact() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MENU_EDITOR_COMPACT, false);
    }

    public static boolean isHapticEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MENU_EDITOR_HAPTIC, false);
    }

    public static Set<String> getHidden(String category) {
        String key = prefKey(category);
        return key == null ? new LinkedHashSet<>() : new LinkedHashSet<>(HihigramPrefs.getCsvSet(key));
    }

    public static void setHidden(String category, Collection<String> items) {
        String key = prefKey(category);
        if (key != null) {
            HihigramPrefs.setCsvSet(key, items);
        }
    }

    public static boolean isHidden(String category, String item) {
        if (item == null) {
            return false;
        }
        String key = prefKey(category);
        return key != null && HihigramPrefs.isCsvMember(key, item);
    }

    public static boolean toggleHidden(String category, String item) {
        String key = prefKey(category);
        return key != null && HihigramPrefs.toggleCsvMember(key, item);
    }

    public static String exportJson() {
        try {
            JSONObject object = new JSONObject();
            object.put(CATEGORY_CHAT_ACTION, HihigramPrefs.getString(HihigramFeatureKeys.HIDDEN_CHAT_ACTION_ITEMS, ""));
            object.put(CATEGORY_MESSAGE, HihigramPrefs.getString(HihigramFeatureKeys.HIDDEN_MESSAGE_MENU_ITEMS, ""));
            object.put(CATEGORY_MEDIA_VIEWER, HihigramPrefs.getString(HihigramFeatureKeys.HIDDEN_MEDIA_VIEWER_ITEMS, ""));
            object.put(CATEGORY_DIALOG, HihigramPrefs.getString(HihigramFeatureKeys.HIDDEN_DIALOG_MENU_ITEMS, ""));
            object.put("compact", isCompact());
            object.put("haptic", isHapticEnabled());
            return object.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static boolean importJson(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return false;
        }
        try {
            JSONObject object = new JSONObject(raw);
            if (object.has(CATEGORY_CHAT_ACTION)) {
                HihigramPrefs.setString(HihigramFeatureKeys.HIDDEN_CHAT_ACTION_ITEMS, object.optString(CATEGORY_CHAT_ACTION, ""));
            }
            if (object.has(CATEGORY_MESSAGE)) {
                HihigramPrefs.setString(HihigramFeatureKeys.HIDDEN_MESSAGE_MENU_ITEMS, object.optString(CATEGORY_MESSAGE, ""));
            }
            if (object.has(CATEGORY_MEDIA_VIEWER)) {
                HihigramPrefs.setString(HihigramFeatureKeys.HIDDEN_MEDIA_VIEWER_ITEMS, object.optString(CATEGORY_MEDIA_VIEWER, ""));
            }
            if (object.has(CATEGORY_DIALOG)) {
                HihigramPrefs.setString(HihigramFeatureKeys.HIDDEN_DIALOG_MENU_ITEMS, object.optString(CATEGORY_DIALOG, ""));
            }
            if (object.has("compact")) {
                HihigramPrefs.setBool(HihigramFeatureKeys.MENU_EDITOR_COMPACT, object.optBoolean("compact", false));
            }
            if (object.has("haptic")) {
                HihigramPrefs.setBool(HihigramFeatureKeys.MENU_EDITOR_HAPTIC, object.optBoolean("haptic", false));
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
