package org.telegram.messenger.hihigram;

import java.util.Locale;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Local media-privacy preferences used by the photo and secret media viewers.
 * Relaxing the TTL save/share gate never bypasses {@code noforwards} or other
 * server-side restrictions; callers must keep those checks separate.
 */
public final class HihigramMediaPrivacy {
    private HihigramMediaPrivacy() {
    }

    public static boolean keepDisappearingMedia() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.KEEP_DISAPPEARING_MEDIA, false);
    }

    public static boolean secretMediaSave() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SECRET_MEDIA_SAVE, false);
    }

    public static boolean alwaysSaveMedia() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.ALWAYS_SAVE_MEDIA, false);
    }

    public static boolean showMediaFileSize() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SHOW_MEDIA_FILE_SIZE, false);
    }

    /**
     * True when a time-limited message may be saved/shared locally because the user
     * opted into keeping or saving disappearing media. {@code ttl <= 0} means the
     * message is not time-limited and is handled by the normal viewer logic.
     */
    public static boolean maybeAllowSaveForTtl(int ttl) {
        if (ttl <= 0) {
            return false;
        }
        return keepDisappearingMedia() || secretMediaSave() || alwaysSaveMedia();
    }

    /** Human-readable media size matching Telegram's file-size units. */
    public static String formatSize(long bytes) {
        if (bytes <= 0) {
            return "0 B";
        }
        if (bytes < 1024) {
            return String.format(Locale.US, "%d B", bytes);
        }
        if (bytes < 1024L * 1024L) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1000L * 1024L * 1024L) {
            return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return String.format(Locale.US, "%.2f GB", (bytes / 1024L / 1024L) / 1000.0);
    }
}
