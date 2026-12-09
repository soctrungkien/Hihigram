package org.telegram.ui.Components;

import android.animation.TimeInterpolator;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.ui.Cells.ChatMessageCell;

import xyz.nextalone.nagram.NaConfig;

/**
 * Shared style helpers for the optional message enter motion.
 *
 * <p>Styles mirror the classic motion presets: a springy pop, a soft scale,
 * a horizontal slide and a plain fade.</p>
 */
public final class MessageMotion {

    public static final int STYLE_POP = 0;
    public static final int STYLE_SMOOTH = 1;
    public static final int STYLE_SLIDE = 2;
    public static final int STYLE_FADE = 3;

    private static final float[] SPEED_FACTORS = {1.35f, 1f, 0.7f};
    private static final TimeInterpolator SPRING = new OvershootInterpolator(1.2f);
    private static final TimeInterpolator EASE = CubicBezierInterpolator.EASE_OUT_QUINT;

    private MessageMotion() {
    }

    public static boolean isEnabled() {
        return NaConfig.INSTANCE.getMessageMotion().Bool();
    }

    public static boolean isOutgoing(View view) {
        if (view instanceof ChatMessageCell) {
            MessageObject message = ((ChatMessageCell) view).getMessageObject();
            return message == null || message.isOutOwner();
        }
        return true;
    }

    public static int getStyle(boolean outgoing) {
        int style = outgoing
                ? NaConfig.INSTANCE.getMessageMotionOutStyle().Int()
                : NaConfig.INSTANCE.getMessageMotionInStyle().Int();
        return style < 0 || style > STYLE_FADE ? STYLE_POP : style;
    }

    public static float getSpeedFactor() {
        int index = NaConfig.INSTANCE.getMessageMotionSpeed().Int();
        return SPEED_FACTORS[index < 0 || index >= SPEED_FACTORS.length ? 1 : index];
    }

    public static long getDuration(long baseDuration) {
        return (long) (baseDuration * getSpeedFactor());
    }

    public static float getStartScale(int style) {
        switch (style) {
            case STYLE_POP:
                return 0.55f;
            case STYLE_SMOOTH:
                return 0.92f;
            default:
                return 1f;
        }
    }

    public static float getSlideOffset(View view, boolean outgoing) {
        final float width = view.getWidth() > 0 ? view.getWidth() : AndroidUtilities.dp(140);
        final float offset = Math.min(AndroidUtilities.dp(48), width * 0.35f);
        return outgoing ? offset : -offset;
    }

    public static TimeInterpolator getInterpolator(int style) {
        return style == STYLE_POP ? SPRING : EASE;
    }
}
