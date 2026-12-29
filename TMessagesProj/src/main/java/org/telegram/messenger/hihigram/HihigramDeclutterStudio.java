package org.telegram.messenger.hihigram;

import java.util.ArrayList;
import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Declutter Studio helpers (new idea 2): preset management, hidden counter and
 * extra monetization switches on top of the P0-1 Declutter page.
 */
public final class HihigramDeclutterStudio {
    public static final String PRESET_CLEAN = "clean";
    public static final String PRESET_PRIVACY = "privacy";
    public static final String PRESET_PERFORMANCE = "performance";
    public static final String PRESET_MINIMAL = "minimal";

    /** Every boolean row that counts as a hidden item. */
    private static final String[] HIDE_KEYS = {
            HihigramFeatureKeys.HIDE_PREMIUM_SETTINGS_ROW, HihigramFeatureKeys.HIDE_STARS_SETTINGS_ROW,
            HihigramFeatureKeys.HIDE_WALLET_SETTINGS_ROW, HihigramFeatureKeys.HIDE_BUSINESS_SETTINGS_ROW,
            HihigramFeatureKeys.HIDE_SEND_GIFT_SETTINGS_ROW, HihigramFeatureKeys.HIDE_HELP_SETTINGS_ROW,
            HihigramFeatureKeys.HIDE_DRAWER_PREMIUM_ROW, HihigramFeatureKeys.HIDE_GIFT_BUTTON,
            HihigramFeatureKeys.HIDE_GIFT_CARDS, HihigramFeatureKeys.HIDE_GIVEAWAY,
            HihigramFeatureKeys.HIDE_TRANSFER_BUTTON, HihigramFeatureKeys.HIDE_STAR_RATING,
            HihigramFeatureKeys.HIDE_STAR_REACTIONS, HihigramFeatureKeys.HIDE_PROFILE_GIFTS,
            HihigramFeatureKeys.HIDE_PROFILE_PREMIUM_BADGE, HihigramFeatureKeys.HIDE_PROFILE_MUSIC,
            HihigramFeatureKeys.HIDE_PROFILE_BUSINESS, HihigramFeatureKeys.HIDE_PROFILE_BALANCE,
            HihigramFeatureKeys.HIDE_PROFILE_STARS, HihigramFeatureKeys.HIDE_PROFILE_SEND_MONEY,
            HihigramFeatureKeys.HIDE_ACTION_LIVE_STREAM, HihigramFeatureKeys.HIDE_ACTION_ARCHIVED_STORIES,
            HihigramFeatureKeys.HIDE_ACTION_SEND_GIFT, HihigramFeatureKeys.HIDE_ACTION_BOOST,
            HihigramFeatureKeys.HIDE_ACTION_ADD_SHORTCUT, HihigramFeatureKeys.HIDE_ACTION_REPORT,
            HihigramFeatureKeys.HIDE_ACTION_CLEAR_HISTORY, HihigramFeatureKeys.HIDE_GREETING_BUTTON,
            HihigramFeatureKeys.HIDE_ARTICLES_EDITOR, HihigramFeatureKeys.HIDE_TODO_BUTTON,
            HihigramFeatureKeys.HIDE_TELEGRAM_AI_BUTTON, HihigramFeatureKeys.HIDE_EMOJI_SEARCH,
            HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_KEYBOARD, HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_RECENTS,
            HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SEARCH, HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SUGGESTIONS,
            HihigramFeatureKeys.DECLUTTER_HIDE_EXTRA_ADS, HihigramFeatureKeys.DECLUTTER_HIDE_PREMIUM_CLUTTER
    };

    private HihigramDeclutterStudio() {
    }

    public static int hiddenCount() {
        int count = 0;
        for (String key : HIDE_KEYS) {
            if (HihigramPrefs.getBool(key, false)) {
                count++;
            }
        }
        return count;
    }

    public static int totalCount() {
        return HIDE_KEYS.length;
    }

    public static boolean minimalMode() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.DECLUTTER_MINIMAL_MODE, false);
    }

    public static boolean hideSponsoredAds() {
        return minimalMode() || HihigramPrefs.getBool(HihigramFeatureKeys.DECLUTTER_HIDE_EXTRA_ADS, false);
    }

    public static boolean hidePremiumClutter() {
        return minimalMode() || HihigramPrefs.getBool(HihigramFeatureKeys.DECLUTTER_HIDE_PREMIUM_CLUTTER, false);
    }

    public static String lastPreset() {
        return HihigramPrefs.getString(HihigramFeatureKeys.DECLUTTER_LAST_PRESET, "");
    }

    public static void setAll(boolean enabled) {
        for (String key : HIDE_KEYS) {
            HihigramPrefs.setBool(key, enabled);
        }
        HihigramPrefs.setBool(HihigramFeatureKeys.DECLUTTER_MINIMAL_MODE, enabled);
    }

    public static void applyClean() {
        setAll(false);
        for (String key : new String[]{
                HihigramFeatureKeys.HIDE_PREMIUM_SETTINGS_ROW, HihigramFeatureKeys.HIDE_STARS_SETTINGS_ROW,
                HihigramFeatureKeys.HIDE_WALLET_SETTINGS_ROW, HihigramFeatureKeys.HIDE_BUSINESS_SETTINGS_ROW,
                HihigramFeatureKeys.HIDE_SEND_GIFT_SETTINGS_ROW, HihigramFeatureKeys.HIDE_HELP_SETTINGS_ROW,
                HihigramFeatureKeys.HIDE_DRAWER_PREMIUM_ROW, HihigramFeatureKeys.HIDE_GIFT_BUTTON,
                HihigramFeatureKeys.HIDE_GIFT_CARDS, HihigramFeatureKeys.HIDE_GIVEAWAY,
                HihigramFeatureKeys.HIDE_TRANSFER_BUTTON, HihigramFeatureKeys.HIDE_STAR_RATING,
                HihigramFeatureKeys.HIDE_STAR_REACTIONS, HihigramFeatureKeys.HIDE_PROFILE_GIFTS,
                HihigramFeatureKeys.HIDE_PROFILE_PREMIUM_BADGE, HihigramFeatureKeys.HIDE_PROFILE_BUSINESS,
                HihigramFeatureKeys.HIDE_PROFILE_STARS, HihigramFeatureKeys.HIDE_PROFILE_BALANCE,
                HihigramFeatureKeys.HIDE_PROFILE_SEND_MONEY, HihigramFeatureKeys.HIDE_ACTION_SEND_GIFT,
                HihigramFeatureKeys.DECLUTTER_HIDE_EXTRA_ADS, HihigramFeatureKeys.DECLUTTER_HIDE_PREMIUM_CLUTTER
        }) {
            HihigramPrefs.setBool(key, true);
        }
        HihigramPrefs.setString(HihigramFeatureKeys.DECLUTTER_LAST_PRESET, PRESET_CLEAN);
    }

    public static void applyPrivacy() {
        for (String key : new String[]{
                HihigramFeatureKeys.HIDE_PROFILE_MUSIC, HihigramFeatureKeys.HIDE_PROFILE_BUSINESS,
                HihigramFeatureKeys.HIDE_PROFILE_BALANCE, HihigramFeatureKeys.HIDE_ACTION_LIVE_STREAM,
                HihigramFeatureKeys.HIDE_ACTION_ARCHIVED_STORIES, HihigramFeatureKeys.HIDE_ACTION_REPORT,
                HihigramFeatureKeys.HIDE_GREETING_BUTTON, HihigramFeatureKeys.HIDE_ARTICLES_EDITOR,
                HihigramFeatureKeys.HIDE_TODO_BUTTON, HihigramFeatureKeys.DECLUTTER_HIDE_EXTRA_ADS
        }) {
            HihigramPrefs.setBool(key, true);
        }
        HihigramPrefs.setString(HihigramFeatureKeys.DECLUTTER_LAST_PRESET, PRESET_PRIVACY);
    }

    public static void applyPerformance() {
        for (String key : new String[]{
                HihigramFeatureKeys.HIDE_EMOJI_SEARCH, HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_KEYBOARD,
                HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_RECENTS, HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SEARCH,
                HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SUGGESTIONS, HihigramFeatureKeys.HIDE_TELEGRAM_AI_BUTTON,
                HihigramFeatureKeys.DECLUTTER_HIDE_PREMIUM_CLUTTER
        }) {
            HihigramPrefs.setBool(key, true);
        }
        HihigramPrefs.setString(HihigramFeatureKeys.DECLUTTER_LAST_PRESET, PRESET_PERFORMANCE);
    }

    /** Minimal = every hide switch plus the global minimal flag. */
    public static void applyMinimal() {
        setAll(true);
        HihigramPrefs.setString(HihigramFeatureKeys.DECLUTTER_LAST_PRESET, PRESET_MINIMAL);
    }

    /** Preview list for the Studio summary: key (short id) + boolean state. */
    public static List<String> previewLines() {
        List<String> lines = new ArrayList<>();
        for (String key : HIDE_KEYS) {
            lines.add(key + "=" + HihigramPrefs.getBool(key, false));
        }
        return lines;
    }
}
