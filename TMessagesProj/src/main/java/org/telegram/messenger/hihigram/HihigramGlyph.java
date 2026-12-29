package org.telegram.messenger.hihigram;

import android.graphics.Color;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-8 Glyph notifications and Quick Settings helpers. Glyph pattern is a
 * local preference consumed by notification builders/accent color; QS tile
 * toggles live in HihigramQuickTileService.
 */
public final class HihigramGlyph {
    private HihigramGlyph() {
    }

    public static boolean glyphEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.GLYPH_NOTIFICATIONS_ENABLED, false);
    }

    public static String pattern() {
        return HihigramPrefs.getString(HihigramFeatureKeys.GLYPH_PATTERN, "pulse");
    }

    public static boolean qsTileEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.QS_TILE_ENABLED, true);
    }

    public static boolean tileProxy() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.QS_TILE_PROXY, false);
    }

    public static boolean tileGhost() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.QS_TILE_GHOST, false);
    }

    public static boolean tileAnonymous() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.QS_TILE_ANONYMOUS, false);
    }

    public static String accentColorRaw() {
        return HihigramPrefs.getString(HihigramFeatureKeys.GLYPH_ACCENT_COLOR, "#3390EC");
    }

    /** Returns parsed ARGB or 0 when invalid/disabled. */
    public static int accentColor() {
        String raw = accentColorRaw();
        try {
            int color = Color.parseColor(raw);
            return Color.rgb(Color.red(color), Color.green(color), Color.blue(color));
        } catch (Exception e) {
            return 0;
        }
    }

    /** Accent for notifications: explicit glyph color, else optional system accent. */
    public static int notificationColorOrDefault(int fallback) {
        if (glyphEnabled()) {
            int color = accentColor();
            if (color != 0) {
                return color;
            }
        }
        if (HihigramSystemTweaks.accentNotificationColor()) {
            return fallback;
        }
        return fallback;
    }
}
