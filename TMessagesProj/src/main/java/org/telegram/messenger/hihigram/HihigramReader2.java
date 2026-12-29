package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Reader 2.0 / Message Filter & Reader helpers (new ideas 5 and 8):
 * media bookmarks, spoiler-collapse preference, bubble style, feed pruning,
 * quick translate and continuous reading.
 */
public final class HihigramReader2 {
    public static final class MediaBookmark {
        public long dialogId;
        public int messageId;
        public String label = "";
        public long date;
        public String mediaType = "";
    }

    private HihigramReader2() {
    }

    public static boolean spoilerCollapse() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.READER2_SPOILER_COLLAPSE, false);
    }

    public static String bubbleStyle() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.READER2_BUBBLE_STYLE, "default");
        if ("compact".equals(value) || "bordered".equals(value) || "flat".equals(value)) {
            return value;
        }
        return "default";
    }

    public static boolean feedPruner() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.READER2_FEED_PRUNER, false);
    }

    public static boolean quickTranslate() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.READER2_QUICK_TRANSLATE, false);
    }

    public static boolean continuousReading() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.READER2_CONTINUOUS, false);
    }

    public static boolean ttsAutoNext() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.READER2_TTS_AUTO_NEXT, false);
    }

    public static List<String> feedKeywords() {
        List<String> result = new ArrayList<>();
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.READER2_FEED_KEYWORDS, "");
        if (TextUtils.isEmpty(raw)) {
            return result;
        }
        for (String part : raw.split(",")) {
            String value = part.trim().toLowerCase(java.util.Locale.ROOT);
            if (!value.isEmpty()) {
                result.add(value);
            }
        }
        return result;
    }

    /** True when the feed pruner should hide a message based on keyword blocklist. */
    public static boolean shouldPruneMessage(CharSequence text) {
        if (!feedPruner() || TextUtils.isEmpty(text)) {
            return false;
        }
        String lower = text.toString().toLowerCase(java.util.Locale.ROOT);
        for (String keyword : feedKeywords()) {
            if (keyword.startsWith("!") ? lower.contains(keyword.substring(1)) : false) {
                return true;
            }
        }
        return false;
    }

    public static List<MediaBookmark> getMediaBookmarks() {
        List<MediaBookmark> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(HihigramPrefs.getString(
                    HihigramFeatureKeys.READER2_MEDIA_BOOKMARKS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                MediaBookmark b = new MediaBookmark();
                b.dialogId = o.optLong("dialogId", 0);
                b.messageId = o.optInt("messageId", 0);
                b.label = o.optString("label", "");
                b.date = o.optLong("date", 0);
                b.mediaType = o.optString("mediaType", "");
                result.add(b);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    public static boolean addMediaBookmark(long dialogId, int messageId, String label, String mediaType) {
        if (dialogId == 0 || messageId == 0) {
            return false;
        }
        List<MediaBookmark> list = getMediaBookmarks();
        for (MediaBookmark b : list) {
            if (b.dialogId == dialogId && b.messageId == messageId) {
                return false;
            }
        }
        MediaBookmark b = new MediaBookmark();
        b.dialogId = dialogId;
        b.messageId = messageId;
        b.label = label == null ? "" : label;
        b.mediaType = mediaType == null ? "" : mediaType;
        b.date = System.currentTimeMillis();
        list.add(0, b);
        while (list.size() > 500) {
            list.remove(list.size() - 1);
        }
        save(list);
        return true;
    }

    public static boolean removeMediaBookmark(long dialogId, int messageId) {
        List<MediaBookmark> list = getMediaBookmarks();
        boolean removed = list.removeIf(b -> b.dialogId == dialogId && b.messageId == messageId);
        if (removed) {
            save(list);
        }
        return removed;
    }

    private static void save(List<MediaBookmark> list) {
        try {
            JSONArray array = new JSONArray();
            for (MediaBookmark b : list) {
                JSONObject o = new JSONObject();
                o.put("dialogId", b.dialogId);
                o.put("messageId", b.messageId);
                o.put("label", b.label);
                o.put("mediaType", b.mediaType);
                o.put("date", b.date);
                array.put(o);
            }
            HihigramPrefs.setString(HihigramFeatureKeys.READER2_MEDIA_BOOKMARKS, array.toString());
        } catch (Exception ignored) {
        }
    }
}
