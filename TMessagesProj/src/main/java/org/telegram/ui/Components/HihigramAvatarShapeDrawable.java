package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Clips an avatar bitmap to one of the Material 3 expressive shapes and can morph between them
 * while slowly rotating. The shape is defined in a 0..100 box and normalized to the view size.
 */
public class HihigramAvatarShapeDrawable extends Drawable {

    public static final String[] SHAPE_NAMES = {
            "Circle", "Square", "Slanted", "Arch", "Semicircle",
            "Oval", "Pill", "Triangle", "Arrow", "Fan",
            "Diamond", "Clamshell", "Pentagon", "Gem", "Very sunny",
            "Sunny", "4-sided cookie", "6-sided cookie", "7-sided cookie", "9-sided cookie",
            "12-sided cookie", "4-leaf clover", "8-leaf clover", "Burst", "Soft burst",
            "Boom", "Soft boom", "Flower", "Puffy", "Puffy diamond",
            "Ghost-ish", "Pixel circle", "Pixel triangle", "Bun", "Heart"
    };

    private static final int POINTS = 128;
    private static final boolean[] CLOSED = new boolean[1];

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix shaderMatrix = new Matrix();
    private final Path path = new Path();
    private final float[] current = new float[POINTS * 2];
    private float[] target = new float[POINTS * 2];
    private float[] from = new float[POINTS * 2];

    private Bitmap bitmap;
    private BitmapShader shader;
    private int shape = 0;
    private float rotation;
    private float morphProgress = 1f;
    private ValueAnimator morphAnimator;
    private ValueAnimator rotationAnimator;

    public HihigramAvatarShapeDrawable() {
        setShape(0, false);
    }

    public int getShape() {
        return shape;
    }

    public String getShapeName() {
        return SHAPE_NAMES[Math.max(0, Math.min(SHAPE_NAMES.length - 1, shape))];
    }

    public Path getClipPath() {
        return path;
    }

    public float getRotationAngle() {
        return rotation;
    }

    public void setBitmap(@Nullable Bitmap value) {
        bitmap = value;
        if (bitmap != null && !bitmap.isRecycled()) {
            shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            paint.setShader(shader);
        } else {
            shader = null;
            paint.setShader(null);
        }
        updateShaderMatrix();
        invalidateSelf();
    }

    public void setShape(int index, boolean animate) {
        index = Math.max(0, Math.min(SHAPE_NAMES.length - 1, index));
        shape = index;
        float[] next = sampleShape(index);
        if (!animate || current[0] == 0f && current[1] == 0f) {
            System.arraycopy(next, 0, current, 0, current.length);
            System.arraycopy(next, 0, target, 0, target.length);
            morphProgress = 1f;
            if (morphAnimator != null) {
                morphAnimator.cancel();
                morphAnimator = null;
            }
        } else {
            System.arraycopy(current, 0, from, 0, from.length);
            target = next;
            morphProgress = 0f;
            if (morphAnimator != null) {
                morphAnimator.cancel();
            }
            morphAnimator = ValueAnimator.ofFloat(0f, 1f);
            morphAnimator.setDuration(480);
            morphAnimator.addUpdateListener(animation -> {
                morphProgress = (float) animation.getAnimatedValue();
                rebuildPath();
                invalidateSelf();
            });
            morphAnimator.start();
        }
        rebuildPath();
        invalidateSelf();
    }

    /** Slow continuous rotation, as in the Material 3 expressive avatar transitions. */
    public void setRotating(boolean rotating) {
        if (rotationAnimator != null) {
            rotationAnimator.cancel();
            rotationAnimator = null;
        }
        if (!rotating) {
            return;
        }
        rotationAnimator = ValueAnimator.ofFloat(0f, 360f);
        rotationAnimator.setDuration(12000);
        rotationAnimator.setRepeatCount(ValueAnimator.INFINITE);
        rotationAnimator.setInterpolator(new LinearInterpolator());
        rotationAnimator.addUpdateListener(animation -> {
            rotation = (float) animation.getAnimatedValue();
            invalidateSelf();
        });
        rotationAnimator.start();
    }

    private void rebuildPath() {
        float w = getBounds().width();
        float h = getBounds().height();
        if (w <= 0 || h <= 0) {
            return;
        }
        path.reset();
        for (int i = 0; i < POINTS; i++) {
            float p = morphProgress;
            float x = from[i * 2] + (target[i * 2] - from[i * 2]) * p;
            float y = from[i * 2 + 1] + (target[i * 2 + 1] - from[i * 2 + 1]) * p;
            float px = x * w / 100f;
            float py = y * h / 100f;
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        path.close();
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) {
        super.onBoundsChange(bounds);
        updateShaderMatrix();
        rebuildPath();
    }

    private void updateShaderMatrix() {
        if (shader == null || bitmap == null) {
            return;
        }
        int w = getBounds().width();
        int h = getBounds().height();
        if (w <= 0 || h <= 0) {
            return;
        }
        float scale = Math.max(w / (float) bitmap.getWidth(), h / (float) bitmap.getHeight());
        shaderMatrix.setScale(scale, scale);
        shaderMatrix.postTranslate((w - bitmap.getWidth() * scale) / 2f, (h - bitmap.getHeight() * scale) / 2f);
        shader.setLocalMatrix(shaderMatrix);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (path.isEmpty()) {
            return;
        }
        int save = canvas.save();
        canvas.rotate(rotation, getBounds().centerX(), getBounds().centerY());
        if (shader != null) {
            canvas.drawPath(path, paint);
        } else {
            paint.setColor(Color.parseColor("#2B2B30"));
            canvas.drawPath(path, paint);
            paint.setShader(null);
        }
        canvas.restoreToCount(save);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return android.graphics.PixelFormat.TRANSPARENT;
    }

    private static float[] sampleShape(int index) {
        Path source = buildShape(index);
        PathMeasure measure = new PathMeasure(source, true);
        float length = measure.getLength();
        float[] result = new float[POINTS * 2];
        float[] pos = new float[2];
        float[] tan = new float[2];
        for (int i = 0; i < POINTS; i++) {
            measure.getPosTan(length * i / POINTS, pos, tan);
            result[i * 2] = pos[0];
            result[i * 2 + 1] = pos[1];
        }
        return result;
    }

    private static Path buildShape(int index) {
        Path p = new Path();
        switch (index) {
            case 0: // Circle
                p.addCircle(50, 50, 48, Path.Direction.CW);
                break;
            case 1: // Square
                p.addRect(4, 4, 96, 96, Path.Direction.CW);
                break;
            case 2: { // Slanted
                p.moveTo(4, 20); p.lineTo(80, 4); p.lineTo(96, 80); p.lineTo(20, 96);
                p.close(); break;
            }
            case 3: { // Arch
                p.moveTo(4, 96); p.lineTo(4, 50);
                p.arcTo(new android.graphics.RectF(4, 4, 96, 96), 180, 180);
                p.lineTo(96, 96); p.close(); break;
            }
            case 4: { // Semicircle
                p.moveTo(4, 96);
                p.arcTo(new android.graphics.RectF(4, 4, 96, 96), 180, 180);
                p.close(); break;
            }
            case 5: // Oval
                p.addOval(new android.graphics.RectF(4, 18, 96, 82), Path.Direction.CW);
                break;
            case 6: { // Pill
                p.addRoundRect(new android.graphics.RectF(4, 28, 96, 72), 22, 22, Path.Direction.CW);
                break;
            }
            case 7: { // Triangle
                p.moveTo(50, 4); p.lineTo(96, 94); p.lineTo(4, 94); p.close(); break;
            }
            case 8: { // Arrow
                p.moveTo(50, 4); p.lineTo(84, 44); p.lineTo(67, 44); p.lineTo(67, 96);
                p.lineTo(33, 96); p.lineTo(33, 44); p.lineTo(16, 44); p.close(); break;
            }
            case 9: { // Fan
                p.moveTo(50, 50);
                p.arcTo(new android.graphics.RectF(4, 4, 96, 96), 200, 140);
                p.close(); break;
            }
            case 10: { // Diamond
                p.moveTo(50, 2); p.lineTo(98, 50); p.lineTo(50, 98); p.lineTo(2, 50); p.close(); break;
            }
            case 11: { // Clamshell
                p.moveTo(8, 96);
                p.cubicTo(8, 20, 92, 20, 92, 96);
                p.lineTo(64, 96);
                p.cubicTo(64, 56, 36, 56, 36, 96);
                p.close(); break;
            }
            case 12: { // Pentagon
                polygon(p, 5, -90); break;
            }
            case 13: { // Gem
                p.moveTo(50, 4); p.lineTo(90, 34); p.lineTo(74, 96); p.lineTo(26, 96); p.lineTo(10, 34); p.close(); break;
            }
            case 14: // Very sunny (12 lobes)
                radial(p, 12, 0.30f, 0f); break;
            case 15: // Sunny (8 lobes)
                radial(p, 8, 0.28f, 0f); break;
            case 16: // 4-sided cookie
                radial(p, 4, 0.20f, 0f); break;
            case 17: // 6-sided cookie
                radial(p, 6, 0.18f, 0f); break;
            case 18: // 7-sided cookie
                radial(p, 7, 0.16f, 0f); break;
            case 19: // 9-sided cookie
                radial(p, 9, 0.14f, 0f); break;
            case 20: // 12-sided cookie
                radial(p, 12, 0.12f, 0f); break;
            case 21: // 4-leaf clover
                radial(p, 4, 0.34f, -0.18f); break;
            case 22: // 8-leaf clover
                radial(p, 8, 0.30f, -0.16f); break;
            case 23: // Burst
                radial(p, 12, 0.48f, 0f); break;
            case 24: // Soft burst
                radial(p, 8, 0.40f, 0.08f); break;
            case 25: // Boom
                radial(p, 20, 0.75f, 0f); break;
            case 26: // Soft boom
                radial(p, 14, 0.55f, 0.10f); break;
            case 27: // Flower
                radial(p, 6, 0.38f, -0.10f); break;
            case 28: // Puffy
                radialSmooth(p, 6, 0.22f); break;
            case 29: // Puffy diamond
                radialSmooth(p, 4, 0.28f); break;
            case 30: { // Ghost-ish
                p.moveTo(8, 96);
                p.lineTo(8, 50);
                p.arcTo(new android.graphics.RectF(8, 4, 92, 92), 180, 180);
                p.lineTo(92, 96);
                p.lineTo(76, 84); p.lineTo(60, 96); p.lineTo(44, 84); p.lineTo(28, 96);
                p.close(); break;
            }
            case 31: { // Pixel circle
                p.moveTo(34, 8); p.lineTo(66, 8); p.lineTo(66, 18); p.lineTo(78, 18);
                p.lineTo(78, 28); p.lineTo(88, 28); p.lineTo(88, 42); p.lineTo(94, 42);
                p.lineTo(94, 58); p.lineTo(88, 58); p.lineTo(88, 72); p.lineTo(78, 72);
                p.lineTo(78, 82); p.lineTo(66, 82); p.lineTo(66, 92); p.lineTo(34, 92);
                p.lineTo(34, 82); p.lineTo(22, 82); p.lineTo(22, 72); p.lineTo(12, 72);
                p.lineTo(12, 58); p.lineTo(6, 58); p.lineTo(6, 42); p.lineTo(12, 42);
                p.lineTo(12, 28); p.lineTo(22, 28); p.lineTo(22, 18); p.lineTo(34, 18); p.close(); break;
            }
            case 32: { // Pixel triangle
                p.moveTo(50, 6); p.lineTo(62, 24); p.lineTo(62, 34); p.lineTo(74, 50);
                p.lineTo(74, 62); p.lineTo(86, 78); p.lineTo(86, 94); p.lineTo(14, 94);
                p.lineTo(14, 78); p.lineTo(26, 78); p.lineTo(26, 62); p.lineTo(38, 62);
                p.lineTo(38, 50); p.lineTo(50, 34); p.close(); break;
            }
            case 33: { // Bun
                p.moveTo(6, 92);
                p.cubicTo(6, 50, 28, 14, 50, 14);
                p.cubicTo(72, 14, 94, 50, 94, 92);
                p.close(); break;
            }
            case 34: { // Heart
                p.moveTo(50, 92);
                p.cubicTo(10, 64, 2, 38, 16, 24);
                p.cubicTo(30, 10, 44, 18, 50, 30);
                p.cubicTo(56, 18, 70, 10, 84, 24);
                p.cubicTo(98, 38, 90, 64, 50, 92);
                p.close(); break;
            }
            default:
                p.addCircle(50, 50, 48, Path.Direction.CW);
        }
        return p;
    }

    private static void polygon(Path p, int sides, float startDegrees) {
        for (int i = 0; i < sides; i++) {
            double a = Math.toRadians(startDegrees + 360f * i / sides);
            float x = (float) (50 + 46 * Math.cos(a));
            float y = (float) (50 + 46 * Math.sin(a));
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
    }

    private static void radial(Path p, int lobes, float amount, float offset) {
        for (int i = 0; i <= 360; i += 3) {
            double a = Math.toRadians(i);
            float r = (float) (42 * (1 + amount * Math.cos(lobes * a) + offset));
            float x = (float) (50 + r * Math.cos(a));
            float y = (float) (50 + r * Math.sin(a));
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
    }

    private static void radialSmooth(Path p, int lobes, float amount) {
        float step = 360f / (lobes * 6);
        for (int i = 0; i <= 360; i += step) {
            double a = Math.toRadians(i);
            float r = (float) (40 * (1 + amount * Math.cos(lobes * a)));
            float x = (float) (50 + r * Math.cos(a));
            float y = (float) (50 + r * Math.sin(a));
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
    }
}
