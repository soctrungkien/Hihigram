package org.telegram.ui.hihigram;

import android.widget.Toast;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P0-1 Declutter / hidden monetization UI settings. */
public class HihigramDeclutterActivity extends HihigramSettingsPageActivity {

    public HihigramDeclutterActivity() {
    }

    @Override
    protected CharSequence getPageTitle() {
        return org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterInfo));

        page.header(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterSettingsHeader));
        page.toggle(HihigramFeatureKeys.HIDE_PREMIUM_SETTINGS_ROW, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHidePremium), false);
        page.toggle(HihigramFeatureKeys.HIDE_STARS_SETTINGS_ROW, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideStars), false);
        page.toggle(HihigramFeatureKeys.HIDE_WALLET_SETTINGS_ROW, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideWallet), false);
        page.toggle(HihigramFeatureKeys.HIDE_BUSINESS_SETTINGS_ROW, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideBusiness), false);
        page.toggle(HihigramFeatureKeys.HIDE_SEND_GIFT_SETTINGS_ROW, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideSendGift), false);
        page.toggle(HihigramFeatureKeys.HIDE_HELP_SETTINGS_ROW, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideHelp), false);
        page.toggle(HihigramFeatureKeys.HIDE_DRAWER_PREMIUM_ROW, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideDrawerPremium), false);
        page.toggle(HihigramFeatureKeys.HIDE_GIFT_BUTTON, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideGiftButton), false);
        page.toggle(HihigramFeatureKeys.HIDE_GIFT_CARDS, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideGiftCards), false);
        page.toggle(HihigramFeatureKeys.HIDE_GIVEAWAY, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideGiveaway), false);
        page.toggle(HihigramFeatureKeys.HIDE_TRANSFER_BUTTON, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideTransfer), false);
        page.toggle(HihigramFeatureKeys.HIDE_STAR_RATING, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideStarRating), false);
        page.toggle(HihigramFeatureKeys.HIDE_STAR_REACTIONS, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideStarReactions), false);

        page.header(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterProfileHeader));
        page.toggle(HihigramFeatureKeys.HIDE_PROFILE_GIFTS, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideProfileGifts), false);
        page.toggle(HihigramFeatureKeys.HIDE_PROFILE_PREMIUM_BADGE, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideProfilePremiumBadge), false);
        page.toggle(HihigramFeatureKeys.HIDE_PROFILE_MUSIC, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideProfileMusic), false);
        page.toggle(HihigramFeatureKeys.HIDE_PROFILE_BUSINESS, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideProfileBusiness), false);
        page.toggle(HihigramFeatureKeys.HIDE_PROFILE_BALANCE, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideProfileBalance), false);
        page.toggle(HihigramFeatureKeys.HIDE_PROFILE_STARS, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideProfileStars), false);
        page.toggle(HihigramFeatureKeys.HIDE_PROFILE_SEND_MONEY, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideProfileSendMoney), false);

        page.header(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterActionHeader));
        page.toggle(HihigramFeatureKeys.HIDE_ACTION_LIVE_STREAM, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideLiveStream), false);
        page.toggle(HihigramFeatureKeys.HIDE_ACTION_ARCHIVED_STORIES, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideArchivedStories), false);
        page.toggle(HihigramFeatureKeys.HIDE_ACTION_SEND_GIFT, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideActionGift), false);
        page.toggle(HihigramFeatureKeys.HIDE_ACTION_BOOST, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideActionBoost), false);
        page.toggle(HihigramFeatureKeys.HIDE_ACTION_ADD_SHORTCUT, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideActionShortcut), false);
        page.toggle(HihigramFeatureKeys.HIDE_ACTION_REPORT, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideActionReport), false);
        page.toggle(HihigramFeatureKeys.HIDE_ACTION_CLEAR_HISTORY, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideActionClear), false);

        page.header(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterOtherHeader));
        page.toggle(HihigramFeatureKeys.HIDE_GREETING_BUTTON, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideGreeting), false);
        page.toggle(HihigramFeatureKeys.HIDE_ARTICLES_EDITOR, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideArticles), false);
        page.toggle(HihigramFeatureKeys.HIDE_TODO_BUTTON, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideTodo), false);
        page.toggle(HihigramFeatureKeys.HIDE_TELEGRAM_AI_BUTTON, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideTelegramAi), false);
        page.toggle(HihigramFeatureKeys.HIDE_EMOJI_SEARCH, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideEmojiSearch), false);
        page.toggle(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_KEYBOARD, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHidePremiumKeyboard), false);
        page.toggle(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_RECENTS, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHidePremiumRecents), false);
        page.toggle(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SEARCH, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHidePremiumSearch), false);
        page.toggle(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SUGGESTIONS, org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHidePremiumSuggestions), false);

        page.header(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterStudioHeader));
        page.info(org.telegram.messenger.LocaleController.formatString(
                R.string.HihigramDeclutterStudioStatus,
                org.telegram.messenger.hihigram.HihigramDeclutterStudio.hiddenCount(),
                org.telegram.messenger.hihigram.HihigramDeclutterStudio.totalCount(),
                org.telegram.messenger.hihigram.HihigramDeclutterStudio.lastPreset()));
        page.toggle(HihigramFeatureKeys.DECLUTTER_MINIMAL_MODE,
                org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterMinimalMode),
                org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterMinimalModeAbout), false);
        page.toggle(HihigramFeatureKeys.DECLUTTER_HIDE_EXTRA_ADS,
                org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideExtraAds),
                org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHideExtraAdsAbout), false);
        page.toggle(HihigramFeatureKeys.DECLUTTER_HIDE_PREMIUM_CLUTTER,
                org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHidePremiumClutter),
                org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterHidePremiumClutterAbout), false);
        page.action(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterStudioMinimal),
                org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterStudioMinimalAbout),
                R.drawable.msg_clear, a -> {
                    org.telegram.messenger.hihigram.HihigramDeclutterStudio.applyMinimal();
                    flash(a, R.string.HihigramDeclutterPresetApplied);
                });
        page.action(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterStudioPreview),
                org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterStudioPreviewAbout),
                R.drawable.msg_info, a -> {
                    java.util.List<String> lines =
                            org.telegram.messenger.hihigram.HihigramDeclutterStudio.previewLines();
                    StringBuilder builder = new StringBuilder();
                    for (String line : lines) {
                        if (builder.length() > 0) {
                            builder.append('\n');
                        }
                        builder.append(line);
                    }
                    showMessage(org.telegram.messenger.LocaleController.getString(
                            R.string.HihigramDeclutterStudioPreview), builder.toString());
                });

        page.header(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterPresetsHeader));
        page.action(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterPresetClean), org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterPresetCleanAbout), R.drawable.msg_clear, a -> {
            String[] keys = {
                    HihigramFeatureKeys.HIDE_PREMIUM_SETTINGS_ROW, HihigramFeatureKeys.HIDE_STARS_SETTINGS_ROW,
                    HihigramFeatureKeys.HIDE_WALLET_SETTINGS_ROW, HihigramFeatureKeys.HIDE_BUSINESS_SETTINGS_ROW,
                    HihigramFeatureKeys.HIDE_SEND_GIFT_SETTINGS_ROW, HihigramFeatureKeys.HIDE_HELP_SETTINGS_ROW,
                    HihigramFeatureKeys.HIDE_DRAWER_PREMIUM_ROW, HihigramFeatureKeys.HIDE_GIFT_BUTTON,
                    HihigramFeatureKeys.HIDE_GIFT_CARDS, HihigramFeatureKeys.HIDE_GIVEAWAY,
                    HihigramFeatureKeys.HIDE_TRANSFER_BUTTON, HihigramFeatureKeys.HIDE_STAR_RATING,
                    HihigramFeatureKeys.HIDE_STAR_REACTIONS, HihigramFeatureKeys.HIDE_PROFILE_GIFTS,
                    HihigramFeatureKeys.HIDE_PROFILE_PREMIUM_BADGE, HihigramFeatureKeys.HIDE_PROFILE_BUSINESS,
                    HihigramFeatureKeys.HIDE_PROFILE_STARS, HihigramFeatureKeys.HIDE_PROFILE_BALANCE,
                    HihigramFeatureKeys.HIDE_PROFILE_SEND_MONEY, HihigramFeatureKeys.HIDE_ACTION_SEND_GIFT
            };
            org.telegram.messenger.hihigram.HihigramDeclutterStudio.applyClean();
            flash(a, R.string.HihigramDeclutterPresetApplied);
        });
        page.action(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterPresetPrivacy), org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterPresetPrivacyAbout), R.drawable.msg_secret, a -> {
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_PROFILE_MUSIC, true);
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_PROFILE_BUSINESS, true);
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_PROFILE_BALANCE, true);
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_ACTION_LIVE_STREAM, true);
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_ACTION_ARCHIVED_STORIES, true);
            org.telegram.messenger.hihigram.HihigramDeclutterStudio.applyPrivacy();
            flash(a, R.string.HihigramDeclutterPresetApplied);
        });
        page.action(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterPresetPerformance), org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterPresetPerformanceAbout), R.drawable.msg_theme, a -> {
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_EMOJI_SEARCH, true);
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_KEYBOARD, true);
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_RECENTS, true);
            HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SEARCH, true);
            org.telegram.messenger.hihigram.HihigramDeclutterStudio.applyPerformance();
            flash(a, R.string.HihigramDeclutterPresetApplied);
        });
        page.action(org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterReset), org.telegram.messenger.LocaleController.getString(R.string.HihigramDeclutterResetAbout), R.drawable.msg_delete, a -> {
            String[] keys = {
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
                    HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SEARCH, HihigramFeatureKeys.HIDE_PREMIUM_EMOJI_SUGGESTIONS
            };
            for (String key : keys) {
                HihigramPrefs.setBool(key, false);
            }
            flash(a, R.string.HihigramDeclutterPresetApplied);
        });
    }

    private void flash(HihigramSettingsPageActivity activity, int stringRes) {
        activity.refresh();
        if (activity.getParentActivity() != null) {
            Toast.makeText(activity.getParentActivity(), LocaleController.getString(stringRes), Toast.LENGTH_SHORT).show();
        }
    }
}
