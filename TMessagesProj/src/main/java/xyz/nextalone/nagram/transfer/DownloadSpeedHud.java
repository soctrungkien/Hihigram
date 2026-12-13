package xyz.nextalone.nagram.transfer;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import xyz.nextalone.nagram.NaConfig;

/**
 * An in-activity, non-interactive HUD. No WindowManager overlay or permission is used.
 *
 * Attach once with {@link #attach(Activity, FrameLayout)}, forward activity onResume/onPause to
 * {@link #setHostResumed(boolean)}, and call {@link #destroy()} in onDestroy. Visibility of this
 * container (or an ancestor) may also be set to INVISIBLE while passcode/other sensitive UI is up.
 * The text child alone is hidden when idle so it can still hear the next progress event.
 */
public final class DownloadSpeedHud extends FrameLayout implements
        NotificationCenter.NotificationCenterDelegate, SharedPreferences.OnSharedPreferenceChangeListener,
        Theme.Colorable {
    private final DownloadProgressTracker tracker = new DownloadProgressTracker();
    private final TextView label;
    private final SharedPreferences preferences;
    private boolean attached;
    private boolean destroyed;
    private boolean hostResumed;
    private boolean observing;
    private boolean tickerScheduled;
    private static final long FADE_DURATION_MS = 180L;
    private static final int BLUR_SCALE = 3;
    private static final long BLUR_INTERVAL_MS = 700L;
    private final Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap blurBitmap;
    private BitmapShader blurShader;
    private boolean capturing;
    private long lastBlurAt;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tickerScheduled = false;
            if (!shouldObserve()) {
                refreshState();
                return;
            }
            renderAndSchedule();
        }
    };
    private final Runnable refresh = this::refreshState;
    private final Runnable appearance = () -> {
        if (!destroyed) {
            updateColors();
        }
    };

    public DownloadSpeedHud(Context context) {
        super(context);
        preferences = NaConfig.getPreferences();
        setClickable(false);
        setFocusable(false);
        setClipChildren(false);
        setClipToPadding(false);

        label = new TextView(context);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        label.setGravity(Gravity.CENTER);
        label.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(7), AndroidUtilities.dp(12), AndroidUtilities.dp(7));
        label.setMaxLines(3);
        label.setVisibility(GONE);
        label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        // Deliberately no live region: a screen reader should not announce throughput every second.
        addView(label, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.END));
        updateColors();
    }

    /** Adds a wrap-content HUD at the top/end of an activity-owned FrameLayout. Main-thread only. */
    public static DownloadSpeedHud attach(Activity activity, FrameLayout root) {
        return attach(activity, root, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT,
                Gravity.TOP | Gravity.END, 12, 12, 12, 0));
    }

    /** Allows the host to position the HUD clear of status bars, cutouts, and action-bar buttons. */
    public static DownloadSpeedHud attach(Activity activity, FrameLayout root, FrameLayout.LayoutParams params) {
        for (int i = 0; i < root.getChildCount(); i++) {
            if (root.getChildAt(i) instanceof DownloadSpeedHud) {
                return (DownloadSpeedHud) root.getChildAt(i);
            }
        }
        DownloadSpeedHud hud = new DownloadSpeedHud(activity);
        root.addView(hud, params);
        return hud;
    }

    /** The host must forward resume/pause; a covered or stopped activity never keeps a ticker. */
    public void setHostResumed(boolean resumed) {
        hostResumed = resumed;
        refreshState();
    }

    /** Also useful immediately after a setting changes if a caller does not persist via ConfigItem. */
    public void refreshSettings() {
        refreshState();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        if (!destroyed) {
            preferences.registerOnSharedPreferenceChangeListener(this);
            refreshState();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        preferences.unregisterOnSharedPreferenceChangeListener(this);
        stopObserving();
        AndroidUtilities.cancelRunOnUIThread(refresh);
        AndroidUtilities.cancelRunOnUIThread(appearance);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (label != null) {
            refreshState();
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (label != null) {
            refreshState();
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key == null || key.equals(NaConfig.INSTANCE.getDownloadSpeedHud().getKey())) {
            AndroidUtilities.cancelRunOnUIThread(refresh);
            AndroidUtilities.runOnUIThread(refresh);
        }
        if (key == null || key.equals(NaConfig.INSTANCE.getTransferHudOpacity().getKey())
                || key.equals(NaConfig.INSTANCE.getTransferHudBlur().getKey())
                || key.equals(NaConfig.INSTANCE.getTransferHudBorder().getKey())) {
            // Appearance is independent of observer state, so rebuild it even while the HUD is hidden.
            AndroidUtilities.cancelRunOnUIThread(appearance);
            AndroidUtilities.runOnUIThread(appearance);
        }
    }

    private boolean shouldObserve() {
        return !destroyed && attached && hostResumed && getWindowVisibility() == VISIBLE && isShown()
                && NaConfig.INSTANCE.getDownloadSpeedHud().Bool();
    }

    private void refreshState() {
        if (label == null) {
            return;
        }
        if (!shouldObserve()) {
            stopObserving();
            return;
        }
        if (!observing) {
            observing = true;
            // Subscribe to each account once; a file is keyed by account as well as location.
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                NotificationCenter center = NotificationCenter.getInstance(account);
                center.addObserver(this, NotificationCenter.fileLoadProgressChanged);
                center.addObserver(this, NotificationCenter.fileLoaded);
                center.addObserver(this, NotificationCenter.fileLoadFailed);
            }
        }
        renderAndSchedule();
    }

    private void stopObserving() {
        if (observing) {
            observing = false;
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                NotificationCenter center = NotificationCenter.getInstance(account);
                center.removeObserver(this, NotificationCenter.fileLoadProgressChanged);
                center.removeObserver(this, NotificationCenter.fileLoaded);
                center.removeObserver(this, NotificationCenter.fileLoadFailed);
            }
        }
        tracker.clear();
        stopTicker();
        hideLabel();
    }

    /** Fade in without restarting an in-progress fade; the HUD stays measurable while animating. */
    private void showLabel() {
        if (label == null || (label.getVisibility() == VISIBLE && label.getAlpha() == 1f)) {
            return;
        }
        label.animate().cancel();
        label.setVisibility(VISIBLE);
        label.animate().alpha(1f).setDuration(FADE_DURATION_MS).start();
    }

    /** Fade out, then collapse the view so it does not occupy layout space while idle. */
    private void hideLabel() {
        if (label == null || label.getVisibility() == GONE) {
            return;
        }
        label.animate().cancel();
        label.animate().alpha(0f).setDuration(FADE_DURATION_MS).withEndAction(() -> {
            if (label.getAlpha() == 0f) {
                label.setVisibility(GONE);
            }
        }).start();
    }

    private void stopTicker() {
        AndroidUtilities.cancelRunOnUIThread(ticker);
        tickerScheduled = false;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        // ImageLoader posts these events on the UI thread. Do not retain background event payloads.
        if (Looper.myLooper() != Looper.getMainLooper()) {
            return;
        }
        if (!shouldObserve()) {
            refreshState();
            return;
        }
        if (args.length == 0 || !(args[0] instanceof String)) {
            return;
        }
        String file = (String) args[0];
        if (id == NotificationCenter.fileLoadProgressChanged) {
            if (args.length < 3 || !(args[1] instanceof Number) || !(args[2] instanceof Number)) {
                return;
            }
            tracker.onProgress(account, file, ((Number) args[1]).longValue(), ((Number) args[2]).longValue(), SystemClock.elapsedRealtime());
        } else if (id == NotificationCenter.fileLoaded || id == NotificationCenter.fileLoadFailed) {
            tracker.onFinished(account, file);
        } else {
            return;
        }
        // Refresh starts immediately for a new transfer; continuing traffic is coalesced to 1 Hz.
        if (label.getVisibility() != VISIBLE || !tickerScheduled || id != NotificationCenter.fileLoadProgressChanged) {
            renderAndSchedule();
        }
    }

    private void renderAndSchedule() {
        DownloadProgressTracker.Snapshot snapshot = tracker.snapshot(SystemClock.elapsedRealtime());
        if (snapshot.activeCount == 0) {
            hideLabel();
            stopTicker();
            return;
        }
        String speed = snapshot.bytesPerSecond < 0 ? LocaleController.getString(R.string.HihigramTransferMeasuring)
                : TransferFormat.rate(snapshot.bytesPerSecond);
        String text = LocaleController.formatString(R.string.HihigramTransferHudLine, speed, snapshot.activeCount);
        if (snapshot.etaSeconds >= 0 && NaConfig.INSTANCE.getEta().Bool()) {
            // Existing localized durations avoid unlabelled/minute-vs-second ambiguity.
            text += "\n" + LocaleController.formatString(R.string.HihigramTransferEta,
                    LocaleController.formatTTLString((int) Math.min(Integer.MAX_VALUE, snapshot.etaSeconds)));
        }
        label.setText(text);
        label.setContentDescription(LocaleController.formatString(R.string.HihigramTransferHudAccessibility, text));
        showLabel();
        updateBlur();
        if (!tickerScheduled) {
            tickerScheduled = true;
            AndroidUtilities.runOnUIThread(ticker, 1000);
        }
    }

    @Override
    public void updateColors() {
        if (label == null) {
            return;
        }
        label.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        int percent = NaConfig.INSTANCE.getTransferHudOpacity().Int();
        if (percent < 0) {
            percent = 0;
        } else if (percent > 100) {
            percent = 100;
        }
        label.setBackground(buildBackground(Math.round(percent * 2.55f),
                NaConfig.INSTANCE.getTransferHudBlur().Bool()));
        blurBitmap = null;
        blurShader = null;
        lastBlurAt = 0;
    }

    /** Captures what is behind the HUD once in a while and blurs it for a real frosted look. */
    private void updateBlur() {
        if (!NaConfig.INSTANCE.getTransferHudBlur().Bool()
                || label.getVisibility() != VISIBLE
                || label.getWidth() <= 0 || label.getHeight() <= 0) {
            return;
        }
        final long now = SystemClock.elapsedRealtime();
        if (blurBitmap != null && now - lastBlurAt < BLUR_INTERVAL_MS) {
            return;
        }
        final ViewParent viewParent = getParent();
        if (!(viewParent instanceof View)) {
            return;
        }
        final View parent = (View) viewParent;
        if (parent.getWidth() <= 0 || parent.getHeight() <= 0) {
            return;
        }
        lastBlurAt = now;

        final int[] hudLocation = new int[2];
        final int[] parentLocation = new int[2];
        getLocationInWindow(hudLocation);
        parent.getLocationInWindow(parentLocation);
        final int left = hudLocation[0] - parentLocation[0] + label.getLeft();
        final int top = hudLocation[1] - parentLocation[1] + label.getTop();
        final int width = Math.max(1, label.getWidth() / BLUR_SCALE);
        final int height = Math.max(1, label.getHeight() / BLUR_SCALE);

        final Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(bitmap);
        canvas.scale(1f / BLUR_SCALE, 1f / BLUR_SCALE);
        canvas.translate(-left, -top);

        capturing = true;
        label.setVisibility(INVISIBLE);
        try {
            parent.draw(canvas);
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            label.setVisibility(VISIBLE);
            capturing = false;
        }

        Utilities.stackBlurBitmap(bitmap, 12);
        blurBitmap = bitmap;
        blurShader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        final Matrix matrix = new Matrix();
        matrix.setScale(BLUR_SCALE, BLUR_SCALE);
        blurShader.setLocalMatrix(matrix);
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (!capturing && blurShader != null && label.getVisibility() == VISIBLE) {
            blurPaint.setShader(blurShader);
            canvas.drawRoundRect(label.getLeft(), label.getTop(), label.getRight(), label.getBottom(),
                    AndroidUtilities.dp(14), AndroidUtilities.dp(14), blurPaint);
            blurPaint.setShader(null);
        }
        super.dispatchDraw(canvas);
    }

    /**
     * Fill alpha follows the opacity setting. Frosted mode layers a soft gradient and a thin glass
     * rim over the translucent fill: a frosted-glass look that needs no window-capture/blur engine
     * (this HUD is an in-activity view, not a WindowManager overlay).
     */
    private Drawable buildBackground(int alpha, boolean frosted) {
        int base = Theme.getColor(Theme.key_windowBackgroundWhite);
        float radius = AndroidUtilities.dp(14);

        GradientDrawable fill = new GradientDrawable();
        fill.setCornerRadius(radius);
        if (frosted) {
            fill.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
            fill.setColors(new int[]{
                    ColorUtils.setAlphaComponent(base, Math.round(alpha * 0.72f)),
                    ColorUtils.setAlphaComponent(base, alpha)
            });
        } else {
            fill.setColor(ColorUtils.setAlphaComponent(base, alpha));
        }
        boolean showBorder = NaConfig.INSTANCE.getTransferHudBorder().Bool();
        if (showBorder) {
            fill.setStroke(AndroidUtilities.dp(1), Theme.getColor(Theme.key_divider));
        }
        if (!frosted || !showBorder) {
            return fill;
        }

        GradientDrawable rim = new GradientDrawable();
        rim.setShape(GradientDrawable.RECTANGLE);
        rim.setCornerRadius(radius);
        rim.setColor(Color.TRANSPARENT);
        rim.setStroke(AndroidUtilities.dp(1), ColorUtils.setAlphaComponent(
                Theme.isCurrentThemeDark() ? Color.WHITE : Color.BLACK, 28));
        LayerDrawable layered = new LayerDrawable(new Drawable[]{fill, rim});
        layered.setLayerInset(1, 1, 1, 1, 1);
        return layered;
    }

    /** Main-thread, idempotent cleanup. Removes the view, all observers, and every pending runnable. */
    public void destroy() {
        if (destroyed) {
            return;
        }
        destroyed = true;
        hostResumed = false;
        preferences.unregisterOnSharedPreferenceChangeListener(this);
        AndroidUtilities.cancelRunOnUIThread(refresh);
        AndroidUtilities.cancelRunOnUIThread(appearance);
        stopObserving();
        ViewParent parent = getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(this);
        }
    }
}
