package org.telegram.messenger.hihigram;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * PiP, playback and small chat UX preferences. Hooks call these helpers instead
 * of reading raw keys so defaults and numeric parsing stay in one place.
 */
public final class HihigramPipPlayback {
    public static final int DEFAULT_DOUBLE_TAP_SEEK_SECONDS = 10;
    public static final int MIN_DOUBLE_TAP_SEEK_SECONDS = 1;
    public static final int MAX_DOUBLE_TAP_SEEK_SECONDS = 120;

    private HihigramPipPlayback() {
    }

    public static boolean swipeToPip() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SWIPE_TO_PIP, false);
    }

    public static boolean pauseOnMinimizeVoice() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PAUSE_ON_MINIMIZE_VOICE, false);
    }

    public static boolean pauseOnMinimizeRound() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PAUSE_ON_MINIMIZE_ROUND, false);
    }

    public static boolean keepAttachButton() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.KEEP_ATTACH_BUTTON, false);
    }

    public static boolean hideChannelSearchButton() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_CHANNEL_SEARCH_BUTTON, false);
    }

    public static boolean hideChannelCallButton() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_CHANNEL_CALL_BUTTON, false);
    }

    public static boolean hideChannelMoneyButton() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_CHANNEL_MONEY_BUTTON, false);
    }

    public static int doubleTapSeekSeconds() {
        String raw;
        try {
            raw = HihigramPrefs.getString(HihigramFeatureKeys.DOUBLE_TAP_SEEK_SECONDS, null);
        } catch (ClassCastException ignored) {
            raw = null;
        }
        return parseDoubleTapSeekSeconds(raw);
    }

    public static int parseDoubleTapSeekSeconds(String raw) {
        if (raw == null) {
            return DEFAULT_DOUBLE_TAP_SEEK_SECONDS;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < MIN_DOUBLE_TAP_SEEK_SECONDS || value > MAX_DOUBLE_TAP_SEEK_SECONDS) {
                return DEFAULT_DOUBLE_TAP_SEEK_SECONDS;
            }
            return value;
        } catch (NumberFormatException ignored) {
            return DEFAULT_DOUBLE_TAP_SEEK_SECONDS;
        }
    }

    public static long doubleTapSeekMs() {
        return doubleTapSeekSeconds() * 1000L;
    }

    public static long seekMs(boolean forward) {
        long ms = doubleTapSeekMs();
        return forward ? ms : -ms;
    }

    /**
     * Keeps an existing viewer fallback (for example NaConfig's double-tap skip time)
     * until the Hihigram value is explicitly stored, so existing users do not lose
     * their configured duration after the port.
     */
    public static long resolveDoubleTapSeekMs(long fallbackMs) {
        String raw;
        try {
            raw = HihigramPrefs.getString(HihigramFeatureKeys.DOUBLE_TAP_SEEK_SECONDS, null);
        } catch (ClassCastException ignored) {
            raw = null;
        }
        if (raw == null || raw.trim().isEmpty()) {
            return fallbackMs > 0 ? fallbackMs : doubleTapSeekMs();
        }
        return parseDoubleTapSeekSeconds(raw) * 1000L;
    }

    public static boolean shouldPauseOnMinimize(boolean round) {
        return round ? pauseOnMinimizeRound() : pauseOnMinimizeVoice();
    }

    public static boolean voiceAutoplayNext() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.VOICE_AUTOPLAY_NEXT, false);
    }

    public static boolean hdrPhotos() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.HDR_PHOTOS, false);
    }
}
