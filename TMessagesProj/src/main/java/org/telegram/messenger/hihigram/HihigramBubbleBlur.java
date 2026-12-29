package org.telegram.messenger.hihigram;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import xyz.nextalone.nagram.NaConfig;

/**
 * Frosted glass backing for translucent chat bubbles. When message
 * transparency is active we paint a softly blurred copy of the bubble shape
 * behind it plus a subtle glass rim, so the wallpaper behind the bubble looks
 * blurred instead of merely faded.
 */
public final class HihigramBubbleBlur {
    private static final Paint BLOB_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint RIM_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF RECT = new RectF();

    private HihigramBubbleBlur() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.BUBBLE_BLUR, true);
    }

    public static boolean shouldDraw() {
        if (!isEnabled()) {
            return false;
        }
        try {
            if (!NaConfig.INSTANCE.getBlurMessages().Bool()) {
                return false;
            }
            int transparency = NaConfig.INSTANCE.getMessageTransparency().Int();
            return transparency > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Draws the blurred frosted layer behind a bubble. Call before drawing the bubble itself. */
    public static void drawBackdrop(Canvas canvas, Rect bounds, boolean outOwner) {
        if (canvas == null || bounds == null || bounds.width() <= 0 || bounds.height() <= 0 || !shouldDraw()) {
            return;
        }
        try {
            float density = AndroidUtilities.density;
            float expand = 3.5f * density;
            float radius = Math.min(bounds.height() / 2f, Math.max(10f * density, 18f * density));
            RECT.set(bounds.left - expand, bounds.top - expand, bounds.right + expand, bounds.bottom + expand);

            int bubbleColor = Theme.getColor(outOwner ? Theme.key_chat_outBubble : Theme.key_chat_inBubble);
            int r = Color.red(bubbleColor);
            int g = Color.green(bubbleColor);
            int b = Color.blue(bubbleColor);

            // Soft blurred halo that mimics the wallpaper behind frosted glass.
            BLOB_PAINT.setMaskFilter(new BlurMaskFilter(10f * density, BlurMaskFilter.Blur.NORMAL));
            BLOB_PAINT.setColor(Color.argb(150, r, g, b));
            BLOB_PAINT.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(RECT, radius, radius, BLOB_PAINT);
            BLOB_PAINT.setMaskFilter(null);

            // Faint translucent pane and rim to give the frosted surface depth.
            boolean dark = Theme.isCurrentThemeDark();
            BLOB_PAINT.setColor(dark ? Color.argb(44, 255, 255, 255) : Color.argb(78, 255, 255, 255));
            canvas.drawRoundRect(RECT, radius, radius, BLOB_PAINT);

            RIM_PAINT.setStyle(Paint.Style.STROKE);
            RIM_PAINT.setStrokeWidth(Math.max(1f, density));
            RIM_PAINT.setColor(dark ? Color.argb(52, 255, 255, 255) : Color.argb(120, 255, 255, 255));
            canvas.drawRoundRect(RECT, radius, radius, RIM_PAINT);
        } catch (Throwable ignored) {
        }
    }
}
