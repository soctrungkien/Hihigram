package org.telegram.messenger.hihigram;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Runtime queries for the P0-1 declutter and P1-12 community/story switches. */
public final class HihigramDeclutter {
    private HihigramDeclutter() {
    }

    public static boolean hidePremiumSettingsRow() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PREMIUM_SETTINGS_ROW, false); }
    public static boolean hideStarsSettingsRow() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_STARS_SETTINGS_ROW, false); }
    public static boolean hideWalletSettingsRow() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_WALLET_SETTINGS_ROW, false); }
    public static boolean hideBusinessSettingsRow() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_BUSINESS_SETTINGS_ROW, false); }
    public static boolean hideSendGiftSettingsRow() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_SEND_GIFT_SETTINGS_ROW, false); }
    public static boolean hideHelpSettingsRow() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_HELP_SETTINGS_ROW, false); }

    /** Generic lookup for settings rows: premium, stars, wallet, business, gift/send_gift, help. */
    public static boolean hideSettingsRow(String type) {
        if (type == null) {
            return false;
        }
        switch (type) {
            case "premium":
                return hidePremiumSettingsRow();
            case "stars":
                return hideStarsSettingsRow();
            case "wallet":
                return hideWalletSettingsRow();
            case "business":
                return hideBusinessSettingsRow();
            case "gift":
            case "send_gift":
                return hideSendGiftSettingsRow();
            case "help":
                return hideHelpSettingsRow();
            default:
                return false;
        }
    }

    public static boolean hideDrawerPremiumRow() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_DRAWER_PREMIUM_ROW, false); }
    public static boolean hideGiftButton() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_GIFT_BUTTON, false); }
    public static boolean hideGiftCards() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_GIFT_CARDS, false); }
    public static boolean hideGiveaway() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_GIVEAWAY, false); }
    public static boolean hideTransferButton() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_TRANSFER_BUTTON, false); }
    public static boolean hideStarRating() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_STAR_RATING, false); }
    public static boolean hideStarReactions() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_STAR_REACTIONS, false); }
    public static boolean hideProfileGifts() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PROFILE_GIFTS, false); }
    public static boolean hideProfilePremiumBadge() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PROFILE_PREMIUM_BADGE, false); }
    public static boolean hideProfileMusic() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PROFILE_MUSIC, false); }
    public static boolean hideProfileBusiness() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PROFILE_BUSINESS, false); }
    public static boolean hideProfileBalance() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PROFILE_BALANCE, false); }
    public static boolean hideProfileStars() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PROFILE_STARS, false); }
    public static boolean hideProfileSendMoney() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PROFILE_SEND_MONEY, false); }
    public static boolean hideGreetingButton() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_GREETING_BUTTON, false); }
    public static boolean hideArticlesEditor() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ARTICLES_EDITOR, false); }
    public static boolean hideTodoButton() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_TODO_BUTTON, false); }
    public static boolean hideTelegramAiButton() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_TELEGRAM_AI_BUTTON, false); }
    public static boolean hideEmojiSearch() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_EMOJI_SEARCH, false); }
    public static boolean hidePremiumEmojiKeyboard() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_KEYBOARD, false); }
    public static boolean hidePremiumEmojiRecents() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_RECENTS, false); }
    public static boolean hidePremiumEmojiSearch() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SEARCH, false); }
    public static boolean hidePremiumEmojiSuggestions() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SUGGESTIONS, false); }

    /** Action-bar hide switches (LiteGram compatible names). */
    public static boolean hideActionItem(String item) {
        if (item == null) {
            return false;
        }
        switch (item) {
            case "live_stream":
                return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ACTION_LIVE_STREAM, false);
            case "archived_stories":
                return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ACTION_ARCHIVED_STORIES, false);
            case "send_gift":
                return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ACTION_SEND_GIFT, false);
            case "boost":
                return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ACTION_BOOST, false);
            case "add_shortcut":
                return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ACTION_ADD_SHORTCUT, false);
            case "report":
                return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ACTION_REPORT, false);
            case "clear_history":
                return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ACTION_CLEAR_HISTORY, false);
            default:
                return false;
        }
    }

    public static String hideCommunitiesMode() {
        return HihigramPrefs.getString(HihigramFeatureKeys.HIDE_COMMUNITIES_MODE, "off");
    }

    public static boolean hideCommunitiesAvatar() {
        String mode = hideCommunitiesMode();
        return "avatar".equals(mode) || "all".equals(mode);
    }

    public static boolean hideCommunitiesAll() {
        return "all".equals(hideCommunitiesMode());
    }

    public static boolean shouldHideCommunityAvatar() {
        return hideCommunitiesAvatar();
    }

    public static boolean shouldHideCommunityAll() {
        return hideCommunitiesAll();
    }

    public static boolean hideArchivedStories() { return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ARCHIVED_STORIES, false); }
    public static boolean archiveStoriesAuto() { return HihigramPrefs.getBool(HihigramFeatureKeys.ARCHIVE_STORIES_AUTO, false); }
    public static boolean ignoreMentions() { return HihigramPrefs.getBool(HihigramFeatureKeys.IGNORE_MENTIONS, false); }
    public static boolean silenceNonContacts() { return HihigramPrefs.getBool(HihigramFeatureKeys.SILENCE_NON_CONTACTS, false); }
}
