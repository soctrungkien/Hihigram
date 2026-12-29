package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import java.util.Locale;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-14 Translator 2.0 preference surface: bubble/compose/on-device/auto-detect
 * flags and small helpers used by the quick-translate UI.
 */
public final class HihigramTranslator2 {
    private HihigramTranslator2() {
    }

    public static boolean bubbleEnabled() {
        return HihigramSystemTweaks.translatorBubble();
    }

    public static boolean composeEnabled() {
        return HihigramSystemTweaks.translatorCompose();
    }

    public static boolean onDeviceEnabled() {
        return HihigramSystemTweaks.translatorOnDevice();
    }

    public static boolean autoDetectEnabled() {
        return HihigramSystemTweaks.translatorAutoDetect();
    }

    public static boolean quickTranslateEnabled() {
        return HihigramReader2.quickTranslate() || bubbleEnabled() || composeEnabled();
    }

    public static boolean isEnglishTarget() {
        String lang = LocaleController.getLocaleStringIso639();
        return lang != null && lang.toLowerCase(Locale.ROOT).startsWith("en");
    }

    /** Target language hint for quick translate; follows the app locale. */
    public static String targetLanguage() {
        String lang = LocaleController.getLocaleStringIso639();
        return TextUtils.isEmpty(lang) ? "en" : lang;
    }

    public static String modeLabel() {
        if (onDeviceEnabled()) {
            return LocaleController.getString(R.string.HihigramTranslator2OnDevice);
        }
        return LocaleController.getString(R.string.HihigramTranslator2Cloud);
    }

    public static String bubblePromptTemplate() {
        String template = HihigramPrefs.getString(HihigramFeatureKeys.AI_TRANSLATION_PROMPT, "");
        if (TextUtils.isEmpty(template)) {
            return HihigramAiHub.DEFAULT_TRANSLATION_PROMPT;
        }
        return template;
    }
}
