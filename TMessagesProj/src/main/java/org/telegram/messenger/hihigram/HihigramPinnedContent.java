package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** P1-4 pinned emojis/hashtags and recent sticker limits. */
public final class HihigramPinnedContent {
    public static final int UNLIMITED_RECENT_STICKER_CAP = 5000;

    private HihigramPinnedContent() {
    }

    public static boolean pinnedEmojisEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PINNED_EMOJIS_ENABLED, false);
    }

    public static boolean pinnedHashtagsEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PINNED_HASHTAGS_ENABLED, false);
    }

    public static List<String> parseTokens(String raw) {
        List<String> result = new ArrayList<>();
        if (TextUtils.isEmpty(raw)) {
            return result;
        }
        Set<String> seen = new LinkedHashSet<>();
        String normalized = raw.replace('\n', ',').replace(';', ',');
        for (String part : normalized.split("[,\\s]+")) {
            String value = part.trim();
            if (!value.isEmpty() && seen.add(value)) {
                result.add(value);
            }
        }
        return result;
    }

    public static List<String> getPinnedEmojis() {
        if (!pinnedEmojisEnabled()) {
            return new ArrayList<>();
        }
        return parseTokens(HihigramPrefs.getString(HihigramFeatureKeys.PINNED_EMOJIS_LIST, ""));
    }

    public static List<String> pinnedEmojis() {
        return getPinnedEmojis();
    }

    public static List<String> getPinnedHashtags() {
        if (!pinnedHashtagsEnabled()) {
            return new ArrayList<>();
        }
        return parseTokens(HihigramPrefs.getString(HihigramFeatureKeys.PINNED_HASHTAGS_LIST, ""));
    }

    public static List<String> pinnedHashtags() {
        return getPinnedHashtags();
    }

    public static boolean hideRecentEmojis() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_RECENT_EMOJIS, false);
    }

    public static boolean unlimitedRecentStickers() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.UNLIMITED_RECENT_STICKERS, false);
    }

    public static boolean removeFavoriteFromRecentStickers() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.REMOVE_FAV_FROM_RECENT_STICKERS, false);
    }

    /** Returns the recent sticker cap; unlimited mode uses a large finite cap so lists stay bounded. */
    public static int recentStickerCap(int fallback) {
        return unlimitedRecentStickers() ? UNLIMITED_RECENT_STICKER_CAP : fallback;
    }
}
