package org.telegram.messenger.hihigram;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** P2-1 appearance helpers: Material 3 styles, liquid glass and player granularity. */
public final class HihigramAppearance2 {
    public static final String STYLE_DEFAULT = "default";
    public static final String STYLE_M3 = "m3";
    public static final String STYLE_EXPRESSIVE = "expressive";
    public static final String STYLE_GLASS = "glass";

    private HihigramAppearance2() {
    }

    public static String m3ListStyle() {
        return HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_M3_LIST_STYLE, STYLE_DEFAULT);
    }

    public static String m3PlayerStyle() {
        return HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_M3_PLAYER_STYLE, STYLE_DEFAULT);
    }

    public static String m3QrStyle() {
        return HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_M3_QR_STYLE, STYLE_DEFAULT);
    }

    public static String playerStyle() {
        return HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_PLAYER_STYLE, "classic");
    }

    public static String playerCanvas() {
        return HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_PLAYER_CANVAS, "off");
    }

    public static String lyricsStyle() {
        return HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_PLAYER_LYRICS_STYLE, "classic");
    }

    public static boolean liquidGlass() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.APPEARANCE_LIQUID_GLASS, false);
    }

    public static int liquidGlassAngle() {
        try {
            return Math.max(0, Math.min(360, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_LIQUID_GLASS_ANGLE, "45").trim())));
        } catch (Exception e) {
            return 45;
        }
    }

    public static int liquidGlassIntensity() {
        try {
            return Math.max(0, Math.min(100, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_LIQUID_GLASS_INTENSITY, "50").trim())));
        } catch (Exception e) {
            return 50;
        }
    }

    public static String profileBubble() {
        return HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_PROFILE_BUBBLE, "off");
    }

    public static String drawerBubble() {
        return HihigramPrefs.getString(HihigramFeatureKeys.APPEARANCE_DRAWER_BUBBLE, "off");
    }

    public static boolean useM3List() {
        return !STYLE_DEFAULT.equals(m3ListStyle());
    }
}
