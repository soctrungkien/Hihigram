package xyz.nextalone.nagram.christmas;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Two-layer, self-throttled snowfall. Touch-transparent and cheap to attach. */
public class HihigramChristmasSnowfallView extends View {

    private static final class Flake {
        float x;
        float y;
        float radius;
        float speed;
        float drift;
        float phase;
        float alpha;
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final List<Flake> farFlakes = new ArrayList<>();
    private final List<Flake> nearFlakes = new ArrayList<>();

    private Theme.ResourcesProvider provider;
    private boolean preview;
    private long lastFrame;
    private float elapsed;

    public HihigramChristmasSnowfallView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClickable(false);
    }

    public void setup(Theme.ResourcesProvider provider, boolean preview) {
        this.provider = provider;
        this.preview = preview;
        refresh();
    }

    public void refresh() {
        if (active()) {
            setVisibility(VISIBLE);
            lastFrame = 0;
            invalidate();
        } else {
            setVisibility(GONE);
        }
    }

    private boolean active() {
        return preview || HihigramChristmasTheme.areEffectsEnabled();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            return;
        }
        int areaBased = Math.min(32, Math.max(12, w * h / 26000));
        initLayer(farFlakes, Math.max(10, areaBased), h, true);
        initLayer(nearFlakes, Math.max(5, areaBased / 2), h, false);
    }

    private void initLayer(List<Flake> flakes, int count, int height, boolean far) {
        flakes.clear();
        for (int i = 0; i < count; i++) {
            Flake flake = new Flake();
            flake.x = random.nextFloat();
            flake.y = random.nextFloat() * height;
            flake.radius = far ? 1f + random.nextFloat() * 1.4f : 2f + random.nextFloat() * 2.2f;
            flake.speed = far ? 12f + random.nextFloat() * 16f : 30f + random.nextFloat() * 36f;
            flake.drift = far ? 3f + random.nextFloat() * 5f : 7f + random.nextFloat() * 12f;
            flake.phase = random.nextFloat() * (float) (Math.PI * 2);
            flake.alpha = far ? 0.25f + random.nextFloat() * 0.2f : 0.45f + random.nextFloat() * 0.3f;
            flakes.add(flake);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!active() || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        elapsed += dt;

        int accent = HihigramChristmasTheme.getEffectAccent(provider);
        int snow = ColorUtils.blendARGB(accent, Color.WHITE, 0.78f);
        paint.setStyle(Paint.Style.FILL);
        drawLayer(canvas, farFlakes, snow, dt, false);
        drawLayer(canvas, nearFlakes, snow, dt, true);

        if (isAttachedToWindow()) {
            postInvalidateOnAnimation();
        }
    }

    private void drawLayer(Canvas canvas, List<Flake> flakes, int color, float dt, boolean near) {
        if (flakes.isEmpty()) {
            return;
        }
        paint.setColor(color);
        paint.setShadowLayer(near ? 3f : 0f, 0f, 0f, color);
        int height = getHeight();
        int width = getWidth();
        for (Flake flake : flakes) {
            flake.y += flake.speed * dt;
            float px = flake.x * width + (float) Math.sin(elapsed * 0.9f + flake.phase) * flake.drift;
            if (flake.y > height + flake.radius) {
                flake.y = -flake.radius;
                flake.x = random.nextFloat();
            }
            paint.setAlpha((int) (flake.alpha * 255));
            canvas.drawCircle(px, flake.y, flake.radius, paint);
        }
        paint.setShadowLayer(0f, 0f, 0f, 0);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
        if (active()) {
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        lastFrame = 0;
        super.onDetachedFromWindow();
    }
}
