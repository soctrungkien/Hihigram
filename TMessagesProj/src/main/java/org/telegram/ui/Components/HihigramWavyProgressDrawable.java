package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;

import androidx.annotation.NonNull;

/** Draws the Material 3 style wavy ring used instead of a plain progress arc. */
public final class HihigramWavyProgressDrawable {
    private static final Path PATH = new Path();
    // One wave every 24 degrees (15 waves per full circle).
    private static final float WAVES_PER_CIRCLE = 15f;

    private HihigramWavyProgressDrawable() {
    }

    public static void draw(@NonNull Canvas canvas, RectF oval, float startAngle, float sweepAngle, Paint paint) {
        final float stroke = paint.getStrokeWidth();
        final float radius = Math.min(oval.width(), oval.height()) / 2f - stroke / 2f;
        if (radius <= 0 || sweepAngle <= 0) {
            return;
        }
        final float cx = oval.centerX();
        final float cy = oval.centerY();
        final float amplitude = Math.max(1.5f, Math.min(radius * 0.18f, Math.max(stroke, 1f) * 2.2f));
        final float phase = (SystemClock.elapsedRealtime() % 1600) / 1600f * (float) (Math.PI * 2);

        PATH.reset();
        boolean first = true;
        final float step = Math.min(2f, Math.max(0.5f, sweepAngle / 90f));
        for (float angle = 0; angle <= sweepAngle; angle += step) {
            final double radians = Math.toRadians(startAngle + angle);
            final float wave = (float) Math.sin(Math.toRadians(angle) * WAVES_PER_CIRCLE + phase);
            final float r = radius + amplitude * wave;
            final float x = cx + (float) (r * Math.cos(radians));
            final float y = cy + (float) (r * Math.sin(radians));
            if (first) {
                PATH.moveTo(x, y);
                first = false;
            } else {
                PATH.lineTo(x, y);
            }
        }
        if (first) {
            return;
        }
        if (sweepAngle >= 359f) {
            PATH.close();
        }
        final Paint.Style style = paint.getStyle();
        if (style != Paint.Style.STROKE) {
            paint.setStyle(Paint.Style.STROKE);
        }
        canvas.drawPath(PATH, paint);
        if (style != Paint.Style.STROKE) {
            paint.setStyle(style);
        }
    }
}
