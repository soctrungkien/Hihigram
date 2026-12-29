package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** P2-14 system tweaks and translator 2.0 preferences. */
public final class HihigramSystemTweaks {
    private HihigramSystemTweaks() {
    }

    public static boolean disableHaptic() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_DISABLE_HAPTIC, false);
    }

    public static boolean disableNextChannel() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_DISABLE_NEXT_CHANNEL, false);
    }

    public static boolean disablePredictiveBack() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_DISABLE_PREDICTIVE_BACK, false);
    }

    public static boolean hideUpdateApp() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_HIDE_UPDATE_APP, false);
    }

    public static boolean quietContactsNag() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_QUIET_CONTACTS_NAG, false);
    }

    public static boolean suppressLanguagePopup() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_SUPPRESS_LANGUAGE_POPUP, false);
    }

    public static boolean translatorBubble() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_TRANSLATOR_BUBBLE, false);
    }

    public static boolean translatorCompose() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_TRANSLATOR_COMPOSE, false);
    }

    public static boolean translatorOnDevice() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_TRANSLATOR_ON_DEVICE, false);
    }

    public static boolean translatorAutoDetect() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_TRANSLATOR_AUTO_DETECT, true);
    }

    public static boolean forceIpv6() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_FORCE_IPV6, false);
    }

    public static boolean activeNoiseSuppression() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_ACTIVE_NOISE_SUPPRESSION, false);
    }

    public static boolean accentNotificationColor() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_ACCENT_NOTIFICATION_COLOR, false);
    }

    public static boolean brailleSpoiler() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_BRAILLE_SPOILER, false);
    }

    public static boolean oomHandler() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_OOM_HANDLER, false);
    }

    public static boolean brandedScreenshots() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_BRANDED_SCREENSHOTS, false);
    }

    public static boolean edgeToEdge() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_EDGE_TO_EDGE, false);
    }

    public static boolean slowNetworkMode() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYS_SLOW_NETWORK, false);
    }

    /** Optional Braille-style spoiler mask; keeps whitespace and punctuation. */
    public static CharSequence brailleSpoiler(CharSequence input) {
        if (!brailleSpoiler() || TextUtils.isEmpty(input)) {
            return input;
        }
        StringBuilder builder = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                builder.append((char) (0x2800 + (c & 0xFF)));
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }
}
