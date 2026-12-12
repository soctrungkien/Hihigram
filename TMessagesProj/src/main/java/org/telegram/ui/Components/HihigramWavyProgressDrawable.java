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

    private HihigramWavyProgressDrawable() {
    }

    public static void draw(@NonNull Canvas canvas, RectF oval, float startAngle, float sweepAngle, Paint paint) {
        final float radius = Math.min(oval.width(), oval.height()) / 2f - paint.getStrokeWidth() / 2f;
        if (radius <= 0 || sweepAngle <= 0) {
            return;
        }
        final float cx = oval.centerX();
        final float cy = oval.centerY();
        final float amplitude = Math.max(1f, radius * 0.075f);
        final float phase = SystemClock.elapsedRealtime() / 320f;
        final float step = sweepAngle >= 360 ? 3f : 2f;

        PATH.reset();
        boolean first = true;
        for (float angle = 0; angle <= sweepAngle; angle += step) {
            double radians = Math.toRadians(startAngle + angle);
            float r = radius + amplitude * (float) Math.sin(radians * 6 + phase);
            float x = cx + (float) (r * Math.cos(radians));
            float y = cy + (float) (r * Math.sin(radians));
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
        canvas.drawPath(PATH, paint);
    }
}
