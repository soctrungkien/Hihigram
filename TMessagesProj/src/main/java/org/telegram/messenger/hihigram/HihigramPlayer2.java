package org.telegram.messenger.hihigram;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Player 2.0 (new idea 9): granular player style, decoder selection, particles,
 * rhythm/canvas options, lyrics size and voice-to-music.
 */
public final class HihigramPlayer2 {
    public static final String STYLE_CLASSIC = "classic";
    public static final String STYLE_COMPACT = "compact";
    public static final String STYLE_M3 = "m3";
    public static final String STYLE_GLASS = "glass";

    private HihigramPlayer2() {
    }

    public static String style() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.PLAYER2_STYLE, STYLE_CLASSIC);
        if (STYLE_COMPACT.equals(value) || STYLE_M3.equals(value) || STYLE_GLASS.equals(value)) {
            return value;
        }
        return STYLE_CLASSIC;
    }

    public static String decoder() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.PLAYER2_DECODER, "default");
        if ("extended_on".equals(value)) {
            return "extended_on";
        }
        if ("extended_prefer".equals(value)) {
            return "extended_prefer";
        }
        return "default";
    }

    /** 0 off, 1 on, 2 prefer, mirroring DefaultRenderersFactory modes. */
    public static int decoderMode() {
        String value = decoder();
        if ("extended_on".equals(value)) {
            return 1;
        }
        if ("extended_prefer".equals(value)) {
            return 2;
        }
        return 0;
    }

    public static boolean particles() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PLAYER2_PARTICLES, false);
    }

    public static boolean rhythm() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PLAYER2_RHYTHM, false);
    }

    public static boolean voiceToMusic() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PLAYER2_VOICE_TO_MUSIC, false);
    }

    public static int lyricsSize() {
        try {
            return Math.max(10, Math.min(40, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.PLAYER2_LYRICS_SIZE, "18").trim())));
        } catch (Exception e) {
            return 18;
        }
    }

    public static int seekStep() {
        try {
            return Math.max(2, Math.min(60, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.PLAYER2_SEEK_STEP, "10").trim())));
        } catch (Exception e) {
            return 10;
        }
    }

    public static String canvasStyle() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.PLAYER2_CANVAS_STYLE, "off");
        if ("bars".equals(value) || "waves".equals(value) || "particles".equals(value)) {
            return value;
        }
        return "off";
    }
}
