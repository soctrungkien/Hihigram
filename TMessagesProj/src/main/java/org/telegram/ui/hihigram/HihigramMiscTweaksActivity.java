package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramMiscTweaks;
import org.telegram.messenger.hihigram.HihigramOriginalNames;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-15 miscellaneous micro features. */
public class HihigramMiscTweaksActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramMiscTweaksTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramMiscTweaksInfo));
        page.header(LocaleController.getString(R.string.HihigramMiscTweaksLabelsHeader));
        page.text(HihigramFeatureKeys.MISC_CUSTOM_GREAT,
                LocaleController.getString(R.string.HihigramMiscTweaksGreat),
                LocaleController.getString(R.string.HihigramMiscTweaksGreatAbout), "Great");
        page.text(HihigramFeatureKeys.MISC_CUSTOM_POOR,
                LocaleController.getString(R.string.HihigramMiscTweaksPoor),
                LocaleController.getString(R.string.HihigramMiscTweaksPoorAbout), "Poor");
        page.text(HihigramFeatureKeys.MISC_CUSTOM_CHANNEL_LABEL,
                LocaleController.getString(R.string.HihigramMiscTweaksChannelLabel), "", "");
        page.toggle(HihigramFeatureKeys.MISC_COLORED_ADMIN_TITLE,
                LocaleController.getString(R.string.HihigramMiscTweaksColoredAdmin), false);

        page.header(LocaleController.getString(R.string.HihigramMiscTweaksNetworkHeader));
        page.text(HihigramFeatureKeys.MISC_CUSTOM_ARTWORK_API,
                LocaleController.getString(R.string.HihigramMiscTweaksArtworkApi),
                LocaleController.getString(R.string.HihigramMiscTweaksArtworkApiAbout), "");
        page.choice(HihigramFeatureKeys.MISC_CUSTOM_IP_STRATEGY,
                LocaleController.getString(R.string.HihigramMiscTweaksIpStrategy),
                LocaleController.getString(R.string.HihigramMiscTweaksIpStrategyAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramMiscTweaksIpSystem),
                        LocaleController.getString(R.string.HihigramMiscTweaksIpV4),
                        LocaleController.getString(R.string.HihigramMiscTweaksIpV6),
                        LocaleController.getString(R.string.HihigramMiscTweaksIpPreferV4),
                        LocaleController.getString(R.string.HihigramMiscTweaksIpPreferV6)
                },
                new String[]{"system", "ipv4", "ipv6", "prefer_ipv4", "prefer_ipv6"}, "system");

        page.header(LocaleController.getString(R.string.HihigramMiscTweaksBehaviorHeader));
        page.toggle(HihigramFeatureKeys.ORIGINAL_NAMES_ENABLED,
                LocaleController.getString(R.string.HihigramOriginalNamesTitle),
                LocaleController.getString(R.string.HihigramOriginalNamesAbout), false);
        page.action(LocaleController.getString(R.string.HihigramOriginalNamesClear),
                LocaleController.getString(R.string.HihigramOriginalNamesClearAbout), a -> {
                    HihigramOriginalNames.clear();
                    toast(R.string.HihigramOriginalNamesCleared);
                });
        page.toggle(HihigramFeatureKeys.MISC_FAKE_HIGH_PERFORMANCE,
                LocaleController.getString(R.string.HihigramMiscTweaksFakePerformance), false);
        page.toggle(HihigramFeatureKeys.MISC_FORCE_VIDEO_REWIND,
                LocaleController.getString(R.string.HihigramMiscTweaksForceRewind), false);
        page.text(HihigramFeatureKeys.MISC_OPEN_URL_BOT_WEBVIEW_REGEX,
                LocaleController.getString(R.string.HihigramMiscTweaksBotWebviewRegex),
                LocaleController.getString(R.string.HihigramMiscTweaksBotWebviewRegexAbout), "");
        page.toggle(HihigramFeatureKeys.MISC_QUICK_TOGGLE_ANONYMOUS,
                LocaleController.getString(R.string.HihigramMiscTweaksQuickAnonymous), false);
        page.choice(HihigramFeatureKeys.MISC_COMMUNITY_AVATAR_TAP,
                LocaleController.getString(R.string.HihigramMiscTweaksCommunityAvatarTap),
                LocaleController.getString(R.string.HihigramMiscTweaksCommunityAvatarTapAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramReader2BubbleDefault),
                        LocaleController.getString(R.string.HihigramMiscTweaksAvatarTapProfile),
                        LocaleController.getString(R.string.HihigramMiscTweaksAvatarTapMenu)
                },
                new String[]{"default", "profile", "menu"}, "default");
        page.text(HihigramFeatureKeys.MISC_DELETED_GIFTS,
                LocaleController.getString(R.string.HihigramMiscTweaksDeletedGifts), "", "");
        page.action(LocaleController.getString(R.string.HihigramMiscTweaksPreview), LocaleController.getString(R.string.HihigramMiscTweaksPreviewAbout), a -> {
                    String text = LocaleController.formatString(R.string.HihigramMiscTweaksPreviewValue,
                            HihigramMiscTweaks.customGreat(), HihigramMiscTweaks.customPoor(),
                            HihigramMiscTweaks.customChannelLabel().isEmpty()
                                    ? "-" : HihigramMiscTweaks.customChannelLabel(),
                            HihigramMiscTweaks.customIpStrategy());
                    showMessage(LocaleController.getString(R.string.HihigramMiscTweaksPreview), text);
                });
    }

    @Override
    protected void onPreferenceChanged(String key) {
        if (HihigramFeatureKeys.ORIGINAL_NAMES_ENABLED.equals(key)) {
            getNotificationCenter().postNotificationName(NotificationCenter.updateInterfaces,
                    MessagesController.UPDATE_MASK_NAME);
        }
    }
}
