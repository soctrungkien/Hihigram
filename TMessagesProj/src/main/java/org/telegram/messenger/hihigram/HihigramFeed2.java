package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.MessageObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-9 Feed 2.0 category/source helpers. The feed module calls into this class
 * to prune messages and to decide which channels are eligible.
 */
public final class HihigramFeed2 {
    public static final String SOURCE_ALL = "all";
    public static final String SOURCE_SELECTED = "selected";
    public static final String SOURCE_UNARCHIVED = "unarchived";

    private HihigramFeed2() {
    }

    public static String sourceMode() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.FEED_SOURCE_MODE, SOURCE_ALL);
        if (SOURCE_SELECTED.equals(value) || SOURCE_UNARCHIVED.equals(value)) {
            return value;
        }
        return SOURCE_ALL;
    }

    public static Set<Long> categoryIds() {
        Set<Long> result = new HashSet<>();
        for (String part : HihigramPrefs.getCsvSet(HihigramFeatureKeys.FEED_CATEGORIES)) {
            try {
                result.add(Long.parseLong(part.trim()));
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    public static boolean unreadBadge() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.FEED_UNREAD_BADGE, false);
    }

    public static boolean hideMuted() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.FEED_HIDE_MUTED, false);
    }

    public static boolean autoMarkRead() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.FEED_AUTO_MARK_READ, false);
    }

    public static int minForward() {
        try {
            return Math.max(0, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.FEED_MIN_FORWARD, "0").trim()));
        } catch (Exception e) {
            return 0;
        }
    }

    public static List<String> keywordFilter() {
        List<String> result = new ArrayList<>();
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.FEED_KEYWORD_FILTER, "");
        for (String part : raw.split("[,\\n]+")) {
            String value = part.trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty()) {
                result.add(value);
            }
        }
        return result;
    }

    public static boolean shouldIncludeChannel(long dialogId, boolean archived) {
        if (SOURCE_UNARCHIVED.equals(sourceMode()) && archived) {
            return false;
        }
        if (SOURCE_SELECTED.equals(sourceMode())) {
            return categoryIds().contains(dialogId);
        }
        return true;
    }

    /** True when the message passes Feed 2.0 filters (muted handled by caller). */
    public static boolean allowMessage(MessageObject message) {
        if (message == null || message.messageOwner == null) {
            return false;
        }
        if (minForward() > 0 && message.messageOwner.fwd_from == null) {
            return false;
        }
        List<String> keywords = keywordFilter();
        if (!keywords.isEmpty()) {
            String text = message.messageText == null ? "" : message.messageText.toString().toLowerCase(Locale.ROOT);
            for (String keyword : keywords) {
                if (keyword.startsWith("!") && text.contains(keyword.substring(1))) {
                    return false;
                }
            }
        }
        if (HihigramReader2.feedPruner() && HihigramReader2.shouldPruneMessage(message.messageText)) {
            return false;
        }
        return true;
    }

    public static ArrayList<MessageObject> filterMessages(ArrayList<MessageObject> input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        if (minForward() <= 0 && keywordFilter().isEmpty() && !HihigramReader2.feedPruner()) {
            return input;
        }
        ArrayList<MessageObject> result = new ArrayList<>(input.size());
        for (MessageObject message : input) {
            if (allowMessage(message)) {
                result.add(message);
            }
        }
        return result;
    }

    public static String describe() {
        return "source=" + sourceMode() + ", categories=" + categoryIds().size()
                + ", minForward=" + minForward() + ", keywords=" + keywordFilter().size();
    }

    public static String categoryLabel(long dialogId) {
        return categoryIds().contains(dialogId) ? "selected" : "not-selected";
    }

    public static boolean isCategorySelected(long dialogId) {
        return categoryIds().contains(dialogId);
    }

    public static boolean toggleCategory(long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        return HihigramPrefs.toggleCsvMember(HihigramFeatureKeys.FEED_CATEGORIES, String.valueOf(dialogId));
    }
}
