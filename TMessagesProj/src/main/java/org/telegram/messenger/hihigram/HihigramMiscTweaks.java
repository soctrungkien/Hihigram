package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** P2-15 micro feature preferences (labels, artwork API, IP strategy, etc.). */
public final class HihigramMiscTweaks {
    private HihigramMiscTweaks() {
    }

    public static String customGreat() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.MISC_CUSTOM_GREAT, "");
        return TextUtils.isEmpty(value) ? "Great" : value;
    }

    public static String customPoor() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.MISC_CUSTOM_POOR, "");
        return TextUtils.isEmpty(value) ? "Poor" : value;
    }

    public static String customChannelLabel() {
        return HihigramPrefs.getString(HihigramFeatureKeys.MISC_CUSTOM_CHANNEL_LABEL, "");
    }

    public static String customArtworkApi() {
        return HihigramPrefs.getString(HihigramFeatureKeys.MISC_CUSTOM_ARTWORK_API, "").trim();
    }

    public static String customIpStrategy() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.MISC_CUSTOM_IP_STRATEGY, "system");
        if ("ipv4".equals(value) || "ipv6".equals(value) || "prefer_ipv6".equals(value) || "prefer_ipv4".equals(value)) {
            return value;
        }
        return "system";
    }

    public static boolean fakeHighPerformance() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MISC_FAKE_HIGH_PERFORMANCE, false);
    }

    public static boolean forceVideoRewind() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MISC_FORCE_VIDEO_REWIND, false);
    }

    public static String openUrlBotWebViewRegex() {
        return HihigramPrefs.getString(HihigramFeatureKeys.MISC_OPEN_URL_BOT_WEBVIEW_REGEX, "");
    }

    public static boolean matchesBotWebView(String url) {
        String regex = openUrlBotWebViewRegex();
        if (TextUtils.isEmpty(regex) || TextUtils.isEmpty(url)) {
            return false;
        }
        try {
            return java.util.regex.Pattern.compile(regex).matcher(url).find();
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean quickToggleAnonymous() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MISC_QUICK_TOGGLE_ANONYMOUS, false);
    }

    public static String communityAvatarTapAction() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.MISC_COMMUNITY_AVATAR_TAP, "default");
        if ("profile".equals(value) || "menu".equals(value)) {
            return value;
        }
        return "default";
    }

    public static boolean coloredAdminTitle() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MISC_COLORED_ADMIN_TITLE, false);
    }

    public static String deletedGiftsConfig() {
        return HihigramPrefs.getString(HihigramFeatureKeys.MISC_DELETED_GIFTS, "");
    }
}
