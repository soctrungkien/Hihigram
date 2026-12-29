package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramTranslator2;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-14 system tweaks and translator 2.0 settings. */
public class HihigramSystemTweaksActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramSystemTweaksTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramSystemTweaksInfo));

        page.header(LocaleController.getString(R.string.HihigramSystemTweaksSystemHeader));
        page.toggle(HihigramFeatureKeys.SYS_DISABLE_HAPTIC,
                LocaleController.getString(R.string.HihigramSystemTweaksDisableHaptic),
                LocaleController.getString(R.string.HihigramSystemTweaksDisableHapticAbout), false);
        page.toggle(HihigramFeatureKeys.SYS_DISABLE_NEXT_CHANNEL,
                LocaleController.getString(R.string.HihigramSystemTweaksDisableNextChannel), false);
        page.toggle(HihigramFeatureKeys.SYS_DISABLE_PREDICTIVE_BACK,
                LocaleController.getString(R.string.HihigramSystemTweaksDisablePredictiveBack), false);
        page.toggle(HihigramFeatureKeys.SYS_HIDE_UPDATE_APP,
                LocaleController.getString(R.string.HihigramSystemTweaksHideUpdateApp),
                LocaleController.getString(R.string.HihigramSystemTweaksHideUpdateAppAbout), false);
        page.toggle(HihigramFeatureKeys.SYS_QUIET_CONTACTS_NAG,
                LocaleController.getString(R.string.HihigramSystemTweaksQuietContactsNag), false);
        page.toggle(HihigramFeatureKeys.SYS_SUPPRESS_LANGUAGE_POPUP,
                LocaleController.getString(R.string.HihigramSystemTweaksSuppressLanguagePopup), false);
        page.toggle(HihigramFeatureKeys.SYS_FORCE_IPV6,
                LocaleController.getString(R.string.HihigramSystemTweaksForceIpv6), false);
        page.toggle(HihigramFeatureKeys.SYS_ACTIVE_NOISE_SUPPRESSION,
                LocaleController.getString(R.string.HihigramSystemTweaksNoiseSuppression), false);
        page.toggle(HihigramFeatureKeys.SYS_ACCENT_NOTIFICATION_COLOR,
                LocaleController.getString(R.string.HihigramSystemTweaksAccentNotification),
                LocaleController.getString(R.string.HihigramSystemTweaksAccentNotificationAbout), false);
        page.toggle(HihigramFeatureKeys.SYS_BRAILLE_SPOILER,
                LocaleController.getString(R.string.HihigramSystemTweaksBrailleSpoiler), false);
        page.toggle(HihigramFeatureKeys.SYS_OOM_HANDLER,
                LocaleController.getString(R.string.HihigramSystemTweaksOomHandler), false);
        page.toggle(HihigramFeatureKeys.SYS_BRANDED_SCREENSHOTS,
                LocaleController.getString(R.string.HihigramSystemTweaksBrandedScreenshots), false);
        page.toggle(HihigramFeatureKeys.SYS_EDGE_TO_EDGE,
                LocaleController.getString(R.string.HihigramSystemTweaksEdgeToEdge), false);
        page.toggle(HihigramFeatureKeys.SYS_SLOW_NETWORK,
                LocaleController.getString(R.string.HihigramSystemTweaksSlowNetwork), false);

        page.header(LocaleController.getString(R.string.HihigramSystemTweaksTranslatorHeader));
        page.toggle(HihigramFeatureKeys.SYS_TRANSLATOR_BUBBLE,
                LocaleController.getString(R.string.HihigramSystemTweaksTranslatorBubble), false);
        page.toggle(HihigramFeatureKeys.SYS_TRANSLATOR_COMPOSE,
                LocaleController.getString(R.string.HihigramSystemTweaksTranslatorCompose), false);
        page.toggle(HihigramFeatureKeys.SYS_TRANSLATOR_ON_DEVICE,
                LocaleController.getString(R.string.HihigramSystemTweaksTranslatorOnDevice), false);
        page.toggle(HihigramFeatureKeys.SYS_TRANSLATOR_AUTO_DETECT,
                LocaleController.getString(R.string.HihigramSystemTweaksTranslatorAutoDetect), true);
        page.action(LocaleController.getString(R.string.HihigramSystemTweaksTranslatorStatus), LocaleController.formatString(R.string.HihigramSystemTweaksTranslatorStatusValue,
                        HihigramTranslator2.modeLabel(), HihigramTranslator2.targetLanguage()), a -> showMessage(LocaleController.getString(R.string.HihigramSystemTweaksTranslatorStatus),
                        LocaleController.formatString(R.string.HihigramSystemTweaksTranslatorStatusDetails,
                                HihigramTranslator2.modeLabel(), HihigramTranslator2.targetLanguage(),
                                HihigramTranslator2.bubbleEnabled() ? getString(R.string.HihigramOn) : getString(R.string.HihigramOff),
                                HihigramTranslator2.composeEnabled() ? getString(R.string.HihigramOn) : getString(R.string.HihigramOff),
                                HihigramTranslator2.quickTranslateEnabled() ? getString(R.string.HihigramOn) : getString(R.string.HihigramOff))));
    }
}
