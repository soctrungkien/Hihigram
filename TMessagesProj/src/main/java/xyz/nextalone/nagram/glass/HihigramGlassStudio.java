package xyz.nextalone.nagram.glass;

import android.graphics.Color;
import android.os.Build;

import androidx.annotation.ColorInt;
import androidx.annotation.Px;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LiteMode;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.utils.glass.GlassDrawable;
import org.telegram.utils.glass.GlassEngine;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tw.nekomimi.nekogram.config.ConfigItem;
import xyz.nextalone.nagram.NaConfig;

/**
 * Native counterpart of the "Liquid Glass Studio" idea: one place that owns the mode, the presets,
 * the sliders and their mapping onto Telegram's real glass engine.
 *
 * <p>The engine only exposes public setters for the refraction intensity, the lens thickness and the
 * tint provider. The refractive index is a private shader input, so it is reached reflectively and a
 * failure is ignored. Bubble opacity, chromatic dispersion and surface expansion have no engine API
 * at all: they are persisted, shown in the preview and reported as visual-only in the UI.
 */
public final class HihigramGlassStudio {

    public static final int MODE_DEFAULT = 0;
    public static final int MODE_ON = 1;
    public static final int MODE_OFF = 2;
    public static final int MODE_DISABLE_BLUR = 3;

    public static final int PRESET_IOS = 0;
    public static final int PRESET_CRYSTAL = 1;
    public static final int PRESET_SUBTLE = 2;
    public static final int PRESET_CUSTOM = 3;

    private static final String[] MODE_KEYS = {"HihigramGlassModeDefault", "HihigramGlassModeOn", "HihigramGlassModeOff", "HihigramGlassModeDisableBlur"};
    private static final String[] PRESET_KEYS = {"HihigramGlassPresetIos", "HihigramGlassPresetCrystal", "HihigramGlassPresetSubtle", "HihigramGlassPresetCustom"};

    private HihigramGlassStudio() {
    }

    public static String[] modeKeys() {
        return MODE_KEYS.clone();
    }

    public static String[] presetKeys() {
        return PRESET_KEYS.clone();
    }

    /** Android 13 is where the runtime shader behind the lens exists. */
    public static boolean isSupported() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return false;
        }
        return isTelegramVersionSupported();
    }

    /**
     * The fork's version code is not Telegram's, so the public version string is parsed instead.
     * An unknown/custom string is treated as supported: the engine itself still guards the API.
     */
    private static boolean isTelegramVersionSupported() {
        try {
            final String version = BuildVars.BUILD_VERSION_STRING;
            final Matcher matcher = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)").matcher(version == null ? "" : version);
            if (!matcher.find()) {
                return true;
            }
            final int major = Integer.parseInt(matcher.group(1));
            final int minor = Integer.parseInt(matcher.group(2));
            final int patch = Integer.parseInt(matcher.group(3));
            return major > 13 || (major == 13 && (minor > 2 || (minor == 2 && patch >= 2)));
        } catch (Throwable e) {
            FileLog.e(e);
            return true;
        }
    }

    public static int getMode() {
        return clamp(NaConfig.INSTANCE.getHihigramGlassMode().Int(), 0, 3);
    }

    public static int getPreset() {
        return clamp(NaConfig.INSTANCE.getHihigramGlassPreset().Int(), 0, 3);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Called when a slider is edited: the named presets no longer describe the values. */
    public static void markCustom() {
        if (getPreset() != PRESET_CUSTOM) {
            NaConfig.INSTANCE.getHihigramGlassPreset().setConfigInt(PRESET_CUSTOM);
        }
    }

    /** tint, bubble, refraction, thickness, index, dispersion, expansion. */
    private static int[] presetValues(int preset) {
        switch (preset) {
            case PRESET_CRYSTAL:
                return new int[]{30, 45, 90, 50, 165, 35, 20};
            case PRESET_SUBTLE:
                return new int[]{20, 80, 25, 15, 130, 8, 5};
            case PRESET_IOS:
            default:
                return new int[]{60, 60, 50, 30, 150, 20, 10};
        }
    }

    /** Writes a preset into the existing config keys. Custom is a marker, it changes nothing. */
    public static void applyPreset(int preset) {
        if (preset == PRESET_CUSTOM) {
            return;
        }
        final int[] values = presetValues(preset);
        NaConfig.INSTANCE.getHihigramGlassTintOpacity().setConfigInt(values[0]);
        NaConfig.INSTANCE.getHihigramGlassBubbleOpacity().setConfigInt(values[1]);
        NaConfig.INSTANCE.getHihigramGlassRefraction().setConfigInt(values[2]);
        NaConfig.INSTANCE.getHihigramGlassEdgeThickness().setConfigInt(values[3]);
        NaConfig.INSTANCE.getHihigramGlassRefractiveIndex().setConfigInt(values[4]);
        NaConfig.INSTANCE.getHihigramGlassDispersion().setConfigInt(values[5]);
        NaConfig.INSTANCE.getHihigramGlassSurfaceExpansion().setConfigInt(values[6]);
        NaConfig.INSTANCE.getHihigramGlassPreset().setConfigInt(preset);
        apply();
    }

    public static void setMode(int mode) {
        NaConfig.INSTANCE.getHihigramGlassMode().setConfigInt(clamp(mode, 0, 3));
        apply();
    }

    public static void setParameter(ConfigItem item, int value, int min, int max) {
        item.setConfigInt(clamp(value, min, max));
        markCustom();
        apply();
    }

    /** Snapshot of the seven sliders, in config storage units. */
    public static final class Params {
        public final int tintOpacity;
        public final int bubbleOpacity;
        public final int refraction;
        public final int edgeThickness;
        public final int refractiveIndex;
        public final int dispersion;
        public final int surfaceExpansion;

        public Params(int tintOpacity, int bubbleOpacity, int refraction, int edgeThickness,
                      int refractiveIndex, int dispersion, int surfaceExpansion) {
            this.tintOpacity = clamp(tintOpacity, 0, 100);
            this.bubbleOpacity = clamp(bubbleOpacity, 0, 100);
            this.refraction = clamp(refraction, 0, 100);
            this.edgeThickness = clamp(edgeThickness, 0, 100);
            this.refractiveIndex = clamp(refractiveIndex, 100, 200);
            this.dispersion = clamp(dispersion, 0, 100);
            this.surfaceExpansion = clamp(surfaceExpansion, 0, 100);
        }

        public static Params fromConfig() {
            return new Params(
                    NaConfig.INSTANCE.getHihigramGlassTintOpacity().Int(),
                    NaConfig.INSTANCE.getHihigramGlassBubbleOpacity().Int(),
                    NaConfig.INSTANCE.getHihigramGlassRefraction().Int(),
                    NaConfig.INSTANCE.getHihigramGlassEdgeThickness().Int(),
                    NaConfig.INSTANCE.getHihigramGlassRefractiveIndex().Int(),
                    NaConfig.INSTANCE.getHihigramGlassDispersion().Int(),
                    NaConfig.INSTANCE.getHihigramGlassSurfaceExpansion().Int());
        }
    }

    /** The single entry point: mode flags first, then the parameters, then a display list rebuild. */
    public static void apply() {
        if (!isSupported()) {
            return;
        }
        try {
            applyMode();
            final Params params = Params.fromConfig();
            for (GlassDrawable drawable : GlassEngine.getStudioDrawables()) {
                if (drawable instanceof BlurredBackgroundDrawable) {
                    applyToDrawable((BlurredBackgroundDrawable) drawable, params);
                }
            }
            GlassEngine.invalidateStudioGlass();
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private static void applyMode() {
        final int mode = getMode();
        if (mode == MODE_ON) {
            LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, true);
            LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, true);
        } else if (mode == MODE_OFF) {
            LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, false);
        } else if (mode == MODE_DISABLE_BLUR) {
            LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, false);
            LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, false);
        }
        // MODE_DEFAULT deliberately leaves the user's Lite Mode settings alone.
        // This also refreshes GlassEngine's static settings generation so existing views redraw.
        GlassEngine.getCurrentGlassSettings();
    }

    /** Maps what the engine can really consume; bubble, dispersion and expansion stay visual-only. */
    public static void applyToDrawable(BlurredBackgroundDrawable drawable, Params params) {
        drawable.setThickness(thicknessPx(params.edgeThickness));
        drawable.setIntensity(refractionFloat(params.refraction));
        setFloatField(drawable, "boundProps", "liquidIndex", params.refractiveIndex / 100f);
        applyTint(drawable, params.tintOpacity);
    }

    /** Closest real equivalent of the lens thickness, in pixels. */
    public static int thicknessPx(int value) {
        return AndroidUtilities.dp(Math.max(1f, value / 5f));
    }

    /** Closest real equivalent of the refraction slider: 0..1.5, 50 -> 0.75 (engine default). */
    public static float refractionFloat(int value) {
        return value / 66.6667f;
    }

    private static void applyTint(BlurredBackgroundDrawable drawable, int opacity) {
        final Object current = getField(drawable, "colorProvider");
        if (current instanceof TintColorProvider) {
            ((TintColorProvider) current).setTintOpacity(opacity);
        } else if (current instanceof BlurredBackgroundColorProvider) {
            setField(drawable, "colorProvider", new TintColorProvider((BlurredBackgroundColorProvider) current, opacity));
        }
        drawable.updateColors();
    }

    /** Negative padding extends the fill past the bounds: the preview's "surface expansion". */
    public static void applyPreviewOnly(BlurredBackgroundDrawable drawable, Params params) {
        drawable.setPadding(-AndroidUtilities.dp(params.surfaceExpansion / 5f));
        drawable.setAlpha(Math.round(255 * params.bubbleOpacity / 100f));
        drawable.invalidateSelf();
    }

    /** Wraps the theme's provider so tint opacity modulates alpha without losing its colors. */
    public static final class TintColorProvider implements BlurredBackgroundColorProvider {
        private final BlurredBackgroundColorProvider base;
        private int tintOpacity;

        public TintColorProvider(BlurredBackgroundColorProvider base, int tintOpacity) {
            this.base = base;
            this.tintOpacity = clamp(tintOpacity, 0, 100);
        }

        public void setTintOpacity(int tintOpacity) {
            this.tintOpacity = clamp(tintOpacity, 0, 100);
        }

        @Override
        public int getShadowColor() {
            return base.getShadowColor();
        }

        @Override
        public int getBackgroundColor() {
            return withAlpha(base.getBackgroundColor(), Math.round(255 * tintOpacity / 100f));
        }

        @Override
        public int getStrokeColorTop() {
            return base.getStrokeColorTop();
        }

        @Override
        public int getStrokeColorBottom() {
            return base.getStrokeColorBottom();
        }

        @Override
        public @ColorInt int getOutlineShadowColor() {
            return base.getOutlineShadowColor();
        }

        @Override
        public @ColorInt int getOutlineColor() {
            return base.getOutlineColor();
        }

        @Override
        public @Px float getOutlineWidth() {
            return base.getOutlineWidth();
        }

        @Override
        public @Px float getShadowRadiusOverride() {
            return base.getShadowRadiusOverride();
        }

        @Override
        public @Px float getShadowDyOverride() {
            return base.getShadowDyOverride();
        }
    }

    @ColorInt
    private static int withAlpha(@ColorInt int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static Object getField(Object target, String fieldName) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                final Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (Throwable e) {
                return null;
            }
        }
        return null;
    }

    private static void setField(Object target, String fieldName, Object value) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                final Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (Throwable e) {
                return;
            }
        }
    }

    private static void setFloatField(Object target, String outerName, String innerName, float value) {
        final Object outer = getField(target, outerName);
        if (outer != null) {
            setFloatField(outer, innerName, value);
        }
    }

    private static void setFloatField(Object target, String fieldName, float value) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                final Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.setFloat(target, value);
                return;
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (Throwable e) {
                return;
            }
        }
    }

    public static String formatIndex(int storedValue) {
        return String.format(Locale.US, "%.2f", clamp(storedValue, 100, 200) / 100f);
    }
}
