package xyz.nextalone.nagram.christmas;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;

/** Twinkling fairy lights plus a few holiday charms, drawn as one lightweight view. */
public class HihigramChristmasLightsView extends View {

    private static final int[] BULB_COLORS = {
            0xFFE53935, 0xFF43A047, 0xFFFFC107, 0xFF29B6F6, 0xFFEC407A
    };
    private static final float[] CHARM_POSITIONS = {0.18f, 0.5f, 0.82f};

    private final Paint wirePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bulbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint charmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wirePath = new Path();

    private Theme.ResourcesProvider provider;
    private boolean preview;
    private long lastFrame;
    private float elapsed;

    public HihigramChristmasLightsView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClickable(false);
        wirePaint.setStyle(Paint.Style.STROKE);
        wirePaint.setStrokeWidth(dp(1));
        charmPaint.setStyle(Paint.Style.FILL);
    }

    public void setup(Theme.ResourcesProvider provider, boolean preview) {
        this.provider = provider;
        this.preview = preview;
        refresh();
    }

    public void refresh() {
        if (preview || HihigramChristmasTheme.areEffectsEnabled()) {
            setVisibility(VISIBLE);
            lastFrame = 0;
            invalidate();
        } else {
            setVisibility(GONE);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if ((!preview && !HihigramChristmasTheme.areEffectsEnabled()) || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        elapsed += dt;

        int width = getWidth();
        float y0 = getHeight() * 0.28f;
        float sag = getHeight() * 0.42f;
        float y1 = y0 + sag;

        int neutral = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider);
        int background = Theme.getColor(Theme.key_windowBackgroundWhite, provider);
        wirePaint.setColor(ColorUtils.blendARGB(neutral, background, 0.45f));
        wirePath.reset();
        wirePath.moveTo(0f, y0);
        wirePath.quadTo(width / 2f, y1 + sag, width, y0);
        canvas.drawPath(wirePath, wirePaint);

        int accent = HihigramChristmasTheme.getEffectAccent(provider);
        float radius = dp(2.6f);
        int count = Math.max(7, Math.min(15, width / dp(34)));
        for (int i = 0; i < count; i++) {
            float t = (i + 0.5f) / count;
            Point p = pointOnWire(width, y0, y1 + sag, t);
            int color = BULB_COLORS[i % BULB_COLORS.length];
            float twinkle = 0.5f + 0.5f * (float) Math.sin(elapsed * (2.2f + (i % 3) * 0.7f) + i * 1.7f);
            bulbPaint.setColor(ColorUtils.blendARGB(color, accent, 0.18f));
            bulbPaint.setAlpha((int) ((0.28f + 0.72f * twinkle) * 255));
            bulbPaint.setShadowLayer(dp(5), 0f, 0f, bulbPaint.getColor());
            canvas.drawCircle(p.x, p.y, radius, bulbPaint);
            bulbPaint.setAlpha((int) ((0.12f + 0.22f * twinkle) * 255));
            canvas.drawCircle(p.x, p.y, radius * 2f, bulbPaint);
            bulbPaint.setShadowLayer(0f, 0f, 0f, 0);
        }

        charmPaint.setColor(ColorUtils.blendARGB(0xFFFFC107, accent, 0.25f));
        for (float t : CHARM_POSITIONS) {
            Point p = pointOnWire(width, y0, y1 + sag, t);
            float charmY = p.y + dp(10);
            float size = dp(3.8f);
            charmPaint.setAlpha((int) ((0.45f + 0.35f * (0.5f + 0.5f * (float) Math.sin(elapsed * 1.3f + t * 9f))) * 255));
            canvas.drawCircle(p.x, charmY, size, charmPaint);
            charmPaint.setColor(ColorUtils.blendARGB(Color.WHITE, accent, 0.1f));
            charmPaint.setAlpha(charmPaint.getAlpha() / 2);
            canvas.drawCircle(p.x, charmY, size * 0.4f, charmPaint);
            charmPaint.setColor(ColorUtils.blendARGB(0xFFFFC107, accent, 0.25f));
        }

        if (isAttachedToWindow()) {
            postInvalidateOnAnimation();
        }
    }

    private static Point pointOnWire(float width, float y0, float controlY, float t) {
        float inv = 1f - t;
        float x = inv * inv * 0f + 2f * inv * t * (width / 2f) + t * t * width;
        float y = inv * inv * y0 + 2f * inv * t * controlY + t * t * y0;
        return new Point(x, y);
    }

    private static final class Point {
        final float x;
        final float y;

        Point(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refresh();
        if (preview || HihigramChristmasTheme.areEffectsEnabled()) {
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        lastFrame = 0;
        super.onDetachedFromWindow();
    }
}
