package tw.nekomimi.nekogram.helpers;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.config.ConfigItem;

/**
 * Draws an outline around chat bubbles.
 */
public final class BubbleOutlineHelper {

    private BubbleOutlineHelper() {
    }

    public static final ConfigItem enabled = NekoConfig.addConfig("HihigramBubbleOutlineEnabled", ConfigItem.configTypeBool, false);
    public static final ConfigItem force = NekoConfig.addConfig("HihigramBubbleOutlineForce", ConfigItem.configTypeBool, true);
    public static final ConfigItem inColor = NekoConfig.addConfig("HihigramBubbleOutlineInColor", ConfigItem.configTypeString, "#FFFFFF");
    public static final ConfigItem outColor = NekoConfig.addConfig("HihigramBubbleOutlineOutColor", ConfigItem.configTypeString, "#FFFFFF");
    public static final ConfigItem size = NekoConfig.addConfig("HihigramBubbleOutlineSize", ConfigItem.configTypeInt, 1);
    public static final ConfigItem alpha = NekoConfig.addConfig("HihigramBubbleOutlineAlpha", ConfigItem.configTypeInt, 3);

    static {
        // These configs are registered lazily from the message renderer, possibly after
        // NekoConfig.loadConfig() already ran. Read them explicitly so they are not reset
        // to defaults on the next start ("enable bubble outline" turning itself off).
        NekoConfig.loadConfigItem(enabled);
        NekoConfig.loadConfigItem(force);
        NekoConfig.loadConfigItem(inColor);
        NekoConfig.loadConfigItem(outColor);
        NekoConfig.loadConfigItem(size);
        NekoConfig.loadConfigItem(alpha);
    }

    public static final float[] SIZE_VALUES = {0.5f, 1f, 1.5f, 2f, 3f};
    public static final float[] ALPHA_VALUES = {0.25f, 0.5f, 0.75f, 1f};

    private static final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static boolean isEnabled() {
        return enabled.Bool();
    }

    private static int parseColor(String raw, int fallback) {
        if (raw == null) {
            return fallback;
        }
        String value = raw.trim();
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        try {
            if (value.length() == 6) {
                return 0xFF000000 | Integer.parseInt(value, 16);
            }
            if (value.length() == 8) {
                return (int) Long.parseLong(value, 16);
            }
        } catch (Exception ignore) {
        }
        return fallback;
    }

    private static int applyAlpha(int color, float factor) {
        int a = Math.round(255f * factor);
        if (a < 0) {
            a = 0;
        }
        if (a > 255) {
            a = 255;
        }
        return (a << 24) | (color & 0xFFFFFF);
    }

    private static int clampIndex(int index, int count) {
        if (index < 0 || index >= count) {
            return 0;
        }
        return index;
    }

    private static boolean isTransparent(boolean out) {
        int color = Theme.getColor(out ? Theme.key_chat_outBubble : Theme.key_chat_inBubble);
        return Color.alpha(color) == 0;
    }

    /**
     * Called right after the bubble path has been filled for a chat message.
     * Only draws when the outline is enabled and the bubble is transparent (or force is on).
     */
    public static void drawOutline(Canvas canvas, Path path, boolean out) {
        if (canvas == null || path == null || !isEnabled()) {
            return;
        }
        if (!force.Bool() && !isTransparent(out)) {
            return;
        }
        int color = parseColor(out ? outColor.String() : inColor.String(), 0xFFFFFFFF);
        float alphaValue = ALPHA_VALUES[clampIndex(alpha.Int(), ALPHA_VALUES.length)];
        float width = SIZE_VALUES[clampIndex(size.Int(), SIZE_VALUES.length)];

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeWidth(Math.max(1f, AndroidUtilities.dp(width)));
        strokePaint.setColor(applyAlpha(color, alphaValue));
        canvas.drawPath(path, strokePaint);
    }
}
