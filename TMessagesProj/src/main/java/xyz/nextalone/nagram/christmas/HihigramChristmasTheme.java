package xyz.nextalone.nagram.christmas;

import android.content.Context;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.Theme;

import java.util.Calendar;
import java.util.Map;
import java.util.WeakHashMap;

import xyz.nextalone.nagram.NaConfig;

/**
 * Native, reversible seasonal theme helper.
 *
 * <p>Nothing in the global theme table is mutated: the helper only hands out a
 * {@link Theme.ResourcesProvider} decorator that derives a handful of colours on the fly.
 * The decorator is a no-op when the Clean style is selected, so removing it (or calling
 * {@link #reset()}) restores the original theme instantly.</p>
 */
public final class HihigramChristmasTheme {

    public static final int STYLE_CLEAN = 0;
    public static final int STYLE_LIQUID_GLASS = 1;
    public static final int STYLE_NEON_AURORA = 2;

    public static final int EFFECTS_AUTO = 0;
    public static final int EFFECTS_ON = 1;
    public static final int EFFECTS_OFF = 2;

    private static final Map<Theme.ResourcesProvider, Theme.ResourcesProvider> WRAPPERS =
            new WeakHashMap<>();

    private static volatile boolean previewForced = false;

    private HihigramChristmasTheme() {
    }

    /** Config value, clamped to a known style so a stale/out-of-range preference cannot misbehave. */
    public static int getStyle() {
        int style = NaConfig.INSTANCE.getHihigramChristmasStyle().Int();
        return style >= STYLE_CLEAN && style <= STYLE_NEON_AURORA ? style : STYLE_CLEAN;
    }

    /** Config value, clamped to Auto / On / Off. */
    public static int getEffectsMode() {
        int mode = NaConfig.INSTANCE.getHihigramChristmasEffects().Int();
        return mode >= EFFECTS_AUTO && mode <= EFFECTS_OFF ? mode : EFFECTS_AUTO;
    }

    /** Effects are seasonal by default: December and the first six days of January. */
    public static boolean isChristmasSeason() {
        return isChristmasSeason(Calendar.getInstance());
    }

    public static boolean isChristmasSeason(Calendar calendar) {
        int month = calendar.get(Calendar.MONTH);
        if (month == Calendar.DECEMBER) {
            return true;
        }
        // the first six days of January still count as the holiday season
        return month == Calendar.JANUARY && calendar.get(Calendar.DAY_OF_MONTH) <= 6;
    }

    public static boolean areEffectsEnabled() {
        int mode = getEffectsMode();
        if (mode == EFFECTS_ON) {
            return true;
        }
        if (mode == EFFECTS_OFF) {
            return false;
        }
        return previewForced || isChristmasSeason();
    }

    public static boolean isThemeActive() {
        return getStyle() != STYLE_CLEAN;
    }

    /** Preview mode is kept across fragment rebuilds triggered by the settings cells. */
    public static void setPreviewForced(boolean forced) {
        previewForced = forced;
    }

    public static boolean isPreviewForced() {
        return previewForced;
    }

    /** Drop cached decorators; the next {@link #wrap} call builds a fresh one. */
    public static void invalidate() {
        synchronized (WRAPPERS) {
            WRAPPERS.clear();
        }
    }

    /** Fully revert to the unthemed state (nothing global was changed, but clear preview state). */
    public static void reset() {
        previewForced = false;
        invalidate();
    }

    /**
     * Decorates a provider (or {@code null} for the default theme) with subtle derived colours.
     * Safe to call repeatedly: one decorator is cached per delegate.
     */
    public static Theme.ResourcesProvider wrap(Theme.ResourcesProvider delegate) {
        if (delegate instanceof ChristmasResourcesProvider) {
            return delegate;
        }
        synchronized (WRAPPERS) {
            Theme.ResourcesProvider cached = WRAPPERS.get(delegate);
            if (cached != null) {
                return cached;
            }
            Theme.ResourcesProvider wrapper = new ChristmasResourcesProvider(delegate);
            WRAPPERS.put(delegate, wrapper);
            return wrapper;
        }
    }

    /** Stand-alone preview usable from any screen without a global hook point. */
    public static View createPreview(Context context, Theme.ResourcesProvider provider) {
        return new HihigramChristmasOverlay(context, provider, true);
    }

    /** Attach the overlay to a fragment root (or any other {@link ViewGroup}) once. */
    public static HihigramChristmasOverlay attachTo(View root, Theme.ResourcesProvider provider, boolean preview) {
        if (!(root instanceof ViewGroup group)) {
            return null;
        }
        return HihigramChristmasOverlay.attach(group, provider, preview);
    }

    private static boolean isThemedKey(int key) {
        return key == Theme.key_windowBackgroundGray
                || key == Theme.key_windowBackgroundWhite
                || key == Theme.key_actionBarDefault
                || key == Theme.key_windowBackgroundWhiteBlueText
                || key == Theme.key_windowBackgroundWhiteBlueText4;
    }

    private static int deriveColor(int key, int base) {
        boolean dark = Theme.isCurrentThemeDark();
        int tint;
        int accent;
        float backgroundStrength;
        if (getStyle() == STYLE_NEON_AURORA) {
            tint = dark ? 0xFF2A1440 : 0xFFF2DBFF;
            accent = dark ? 0xFFE46BFF : 0xFF8E24AA;
            backgroundStrength = 0.075f;
        } else {
            tint = dark ? 0xFF12303B : 0xFFDCEFFF;
            accent = dark ? 0xFF67D4E8 : 0xFF1976D2;
            backgroundStrength = 0.06f;
        }
        if (key == Theme.key_windowBackgroundWhiteBlueText || key == Theme.key_windowBackgroundWhiteBlueText4) {
            return ColorUtils.blendARGB(base, accent, dark ? 0.28f : 0.34f);
        }
        return ColorUtils.blendARGB(base, tint, backgroundStrength);
    }

    /** Accent used by the effect views; always derived from the live theme + selected style. */
    public static int getEffectAccent(Theme.ResourcesProvider provider) {
        int base = Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, provider);
        if (getStyle() == STYLE_NEON_AURORA) {
            return ColorUtils.blendARGB(base, 0xFFE46BFF, 0.6f);
        }
        return ColorUtils.blendARGB(base, 0xFF67D4E8, 0.5f);
    }

    private static final class ChristmasResourcesProvider implements Theme.ResourcesProvider {
        private final Theme.ResourcesProvider delegate;

        private ChristmasResourcesProvider(Theme.ResourcesProvider delegate) {
            this.delegate = delegate;
        }

        @Override
        public int getColor(int key) {
            int base = Theme.getColor(key, delegate);
            if (!isThemeActive() || !isThemedKey(key)) {
                return base;
            }
            return deriveColor(key, base);
        }

        @Override
        public void setAnimatedColor(int key, int color) {
            if (delegate != null) {
                delegate.setAnimatedColor(key, color);
            }
        }

        @Override
        public Drawable getDrawable(String drawableKey) {
            return delegate == null ? null : delegate.getDrawable(drawableKey);
        }

        @Override
        public Paint getPaint(String paintKey) {
            return delegate == null ? Theme.getThemePaint(paintKey) : delegate.getPaint(paintKey);
        }

        @Override
        public boolean hasGradientService() {
            return delegate != null && delegate.hasGradientService();
        }

        @Override
        public boolean isDark() {
            return delegate == null ? Theme.isCurrentThemeDark() : delegate.isDark();
        }

        @Override
        public void applyServiceShaderMatrix(int w, int h, float translationX, float translationY) {
            if (delegate != null) {
                delegate.applyServiceShaderMatrix(w, h, translationX, translationY);
            } else {
                Theme.applyServiceShaderMatrix(w, h, translationX, translationY);
            }
        }

        @Override
        public ColorFilter getAnimatedEmojiColorFilter() {
            return delegate == null ? Theme.chat_animatedEmojiTextColorFilter : delegate.getAnimatedEmojiColorFilter();
        }

        @Override
        public boolean isCompactMode() {
            return delegate == null ? SharedConfig.compactMode : delegate.isCompactMode();
        }
    }
}
