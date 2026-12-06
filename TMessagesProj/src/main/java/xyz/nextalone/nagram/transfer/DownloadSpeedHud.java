package xyz.nextalone.nagram.transfer;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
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
        if (snapshot.etaSeconds >= 0) {
            // Existing localized durations avoid unlabelled/minute-vs-second ambiguity.
            text += "\n" + LocaleController.formatString(R.string.HihigramTransferEta,
                    LocaleController.formatTTLString((int) Math.min(Integer.MAX_VALUE, snapshot.etaSeconds)));
        }
        label.setText(text);
        label.setContentDescription(LocaleController.formatString(R.string.HihigramTransferHudAccessibility, text));
        showLabel();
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
        GradientDrawable background = new GradientDrawable();
        background.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        background.setCornerRadius(AndroidUtilities.dp(14));
        background.setStroke(AndroidUtilities.dp(1), Theme.getColor(Theme.key_divider));
        label.setBackground(background);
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
        stopObserving();
        ViewParent parent = getParent();
        if (parent instanceof ViewGroup) {
            ((ViewGroup) parent).removeView(this);
        }
    }
}
