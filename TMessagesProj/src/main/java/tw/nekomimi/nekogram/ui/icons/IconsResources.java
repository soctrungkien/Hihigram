package tw.nekomimi.nekogram.ui.icons;

import android.annotation.SuppressLint;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

import androidx.annotation.Nullable;

import org.telegram.messenger.FileLog;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import xyz.nextalone.nagram.NaConfig;

/**
 * Resources wrapper that applies icon replacement as one priority chain:
 *
 * <ol>
 *     <li>imported .icons pack (see {@link IconPackManager}),</li>
 *     <li>Nagram XF builtin icon set (Solar/Remix, see {@link BaseIconPacks}),</li>
 *     <li>the original Telegram drawable.</li>
 * </ol>
 *
 * <p>The chain is resolved once per request. The builtin set is looked up through
 * {@link #getOriginalDrawableForDensity(int, int, Theme)}, which goes straight to
 * {@code Resources.getDrawableForDensity}, so a converted icon is never fed back into
 * this chain. {@code super.getDrawable} is deliberately never used here: on some platform
 * versions it dispatches to {@link #getDrawableForDensity(int, int, Theme)} again and would
 * re-enter the chain.
 *
 * <p>{@link #wrap(Resources)} lets code that receives an arbitrary Context (a service,
 * a widget, the application context, a secondary activity) get the same chain instead of
 * bypassing it. It returns the argument unchanged when it already is an
 * {@code IconsResources} (for example the one installed by LaunchActivity), so a request
 * is never resolved twice.
 */
@SuppressLint("UseCompatLoadingForDrawables")
public class IconsResources extends Resources {

    public static final int ICON_REPLACE_SOLAR = 1;
    public static final int ICON_REPLACE_REMIX = 2;

    /**
     * One wrapper per base Resources. Weak keys: a wrapper holds no reference to its base,
     * so an activity's resources can still be collected.
     */
    private static final Map<Resources, IconsResources> WRAPPED =
            Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * Cached ConstantStates are keyed by resource id + density + theme identity +
     * configuration. Sharing themed state between different themes (or between different
     * configurations) is what made icons render with the wrong colour or disappear.
     */
    private final LruCache<String, Drawable.ConstantState> constantStates = new LruCache<>(300);
    private final Map<Integer, String> resourceNames = new ConcurrentHashMap<>();
    /** Diagnostic de-duplication so a missing icon is logged once, not on every draw. */
    private final Set<String> loggedProblems = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    public IconsResources(Resources resources) {
        super(resources.getAssets(), resources.getDisplayMetrics(), resources.getConfiguration());
    }

    /**
     * Returns {@code resources} itself if it already applies the icon chain, otherwise a
     * cached {@link IconsResources} over it. Never returns null for non-null input and
     * never throws for asset-only or otherwise unusual Resources implementations.
     */
    public static Resources wrap(Resources resources) {
        if (resources == null || resources instanceof IconsResources) {
            // Already wrapped (e.g. LaunchActivity.customResources) -> never double wrap.
            return resources;
        }
        try {
            if (resources.getAssets() == null || resources.getDisplayMetrics() == null
                    || resources.getConfiguration() == null) {
                FileLog.d("IconsResources: not wrapping incomplete resources");
                return resources;
            }
            synchronized (WRAPPED) {
                IconsResources wrapped = WRAPPED.get(resources);
                // A cached wrapper keeps the configuration it was built with; rebuild it
                // when the base resources changed (locale, layout direction, density).
                if (wrapped != null && !wrapped.getConfiguration().equals(resources.getConfiguration())) {
                    WRAPPED.remove(resources);
                    wrapped = null;
                }
                if (wrapped == null) {
                    wrapped = new IconsResources(resources);
                    WRAPPED.put(resources, wrapped);
                }
                return wrapped;
            }
        } catch (Throwable e) {
            // An unusual Resources implementation must not crash icon loading.
            FileLog.e("IconsResources: cannot wrap resources", e);
            return resources;
        }
    }

    @Override
    public Drawable getDrawable(int id) throws NotFoundException {
        return resolve(id, 0, null);
    }

    @Override
    public Drawable getDrawable(int id, @Nullable Theme theme) throws NotFoundException {
        return resolve(id, 0, theme);
    }

    @Nullable
    @Override
    public Drawable getDrawableForDensity(int id, int density, @Nullable Theme theme) {
        return resolve(id, density, theme);
    }

    @Nullable
    @Override
    public Drawable getDrawableForDensity(int id, int density) throws NotFoundException {
        return resolve(id, density, null);
    }

    /**
     * Single resolution pass: user pack -> builtin icon set -> original.
     * Every failed layer is logged once; a failure never short-circuits the next layer.
     */
    private Drawable resolve(int id, int density, @Nullable Theme theme) {
        final int mapped = getConversion(id);

        Drawable fromPack = fromPack(id, mapped, density, theme);
        if (fromPack != null) {
            return fromPack;
        }

        if (mapped != id) {
            try {
                Drawable builtin = getOriginalDrawableForDensity(mapped, density, theme);
                if (builtin != null) {
                    return builtin;
                }
                logProblemOnce("builtin|" + mapped, "builtin icon for '" + nameOf(id)
                        + "' (id=" + hex(id) + ") resolved to nothing; using the original drawable");
            } catch (NotFoundException e) {
                logProblemOnce("builtin-map|" + mapped, "builtin mapping for '" + nameOf(id)
                        + "' points to a missing resource; using the original drawable");
            }
        }

        Drawable original = getOriginalDrawableForDensity(id, density, theme);
        if (original == null) {
            logProblemOnce("original|" + id, "no drawable at all for '" + nameOf(id)
                    + "' (id=" + hex(id) + "); the icon will be blank");
        }
        return original;
    }

    /**
     * First layer: an imported .icons pack. Returns null when no active pack has this icon,
     * when the file cannot be decoded, or when the pack is blacklisted for this resource.
     */
    @Nullable
    private Drawable fromPack(int id, int mapped, int density, @Nullable Theme theme) {
        String name = null;
        try {
            name = resourceNames.get(id);
            if (name == null) {
                name = getResourceEntryName(id);
                resourceNames.put(id, name);
            }
            IconPackManager manager = IconPackManager.getInstance();
            if (!manager.hasIcon(name)) {
                return null;
            }
            if (IconPackManager.isBlacklisted(name)) {
                logProblemOnce("pack-blacklist|" + name, "pack declares '" + name
                        + "' but it is blacklisted; keeping the original drawable");
                return null;
            }
            // Size the replacement like the icon it overlays (builtin variant if selected).
            // A missing hint must never become a 0x0 request: that is what makes a pack
            // bitmap render tiny/blank in the host ImageView. Fall back to density 0 and
            // finally to a 24dp default instead.
            Drawable base = null;
            try {
                base = getOriginalDrawableForDensity(mapped, density, theme);
            } catch (Throwable ignored) {
            }
            if (base == null && mapped != id) {
                try {
                    base = getOriginalDrawableForDensity(id, density, theme);
                } catch (Throwable ignored) {
                }
            }
            int width = base != null ? base.getIntrinsicWidth() : 0;
            int height = base != null ? base.getIntrinsicHeight() : 0;
            int defaultSize = Math.max(1, Math.round(24 * getDisplayMetrics().density));
            if (width <= 0) {
                width = base != null && base.getBounds().width() > 0 ? base.getBounds().width() : defaultSize;
            }
            if (height <= 0) {
                height = base != null && base.getBounds().height() > 0 ? base.getBounds().height() : defaultSize;
            }
            if (isUnsafeToReplace(base)) {
                // Replacing an animated or stretchable drawable with a static bitmap breaks
                // its contract (and often renders nothing): keep the original.
                logProblemOnce("pack-type|" + name, "pack declares '" + name
                        + "' but the original is an animated/nine-patch drawable; keeping it");
                return null;
            }
            Drawable replacement = manager.getDrawable(this, name, density, width, height);
            if (replacement == null) {
                logProblemOnce("pack|" + name, "pack declares '" + name
                        + "' but no drawable could be loaded; falling through to builtin/original");
            } else if (replacement.getIntrinsicWidth() <= 0 || replacement.getIntrinsicHeight() <= 0) {
                logProblemOnce("pack-size|" + name, "pack drawable for '" + name
                        + "' has suspicious size " + replacement.getIntrinsicWidth() + "x"
                        + replacement.getIntrinsicHeight() + "; icon may render blank");
            }
            return replacement;
        } catch (Throwable e) {
            logProblemOnce("pack-error|" + (name == null ? hex(id) : name),
                    "cannot resolve pack icon '" + name + "' (id=" + hex(id) + ")", e);
            return null;
        }
    }

    private static boolean isUnsafeToReplace(Drawable drawable) {
        if (drawable == null) {
            return false;
        }
        return drawable instanceof android.graphics.drawable.AnimationDrawable
                || drawable instanceof android.graphics.drawable.AnimatedStateListDrawable
                || drawable instanceof android.graphics.drawable.NinePatchDrawable
                || (android.os.Build.VERSION.SDK_INT >= 21
                        && drawable instanceof android.graphics.drawable.AnimatedVectorDrawable);
    }

    private void logProblemOnce(String key, String message) {
        logProblemOnce(key, message, null);
    }

    private void logProblemOnce(String key, String message, Throwable e) {
        if (loggedProblems.add(key)) {
            if (e == null) {
                FileLog.e("IconsResources: " + message);
            } else {
                FileLog.e("IconsResources: " + message, e);
            }
        }
    }

    private static String hex(int id) {
        return "0x" + Integer.toHexString(id);
    }

    private String nameOf(int id) {
        String name = resourceNames.get(id);
        if (name != null) {
            return name;
        }
        try {
            name = getResourceEntryName(id);
            resourceNames.put(id, name);
            return name;
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    /**
     * Original Telegram drawable with the builtin Nagram XF icon set applied, but without
     * user packs. This is the terminal lookup: {@code super.getDrawableForDensity} does not
     * call back into the overridden methods (unlike {@code super.getDrawable}, which would
     * dispatch to {@link #getDrawableForDensity(int, int, Theme)} and start the chain again).
     *
     * <p>The theme and configuration are part of the cache key. A ConstantState that has
     * already baked in a theme's colours ({@code !canApplyTheme()}) must never be reused
     * under a different theme, and the framework already keeps its own per-id state cache
     * for themeable states, so those are not duplicated here.
     */
    @Nullable
    public Drawable getOriginalDrawableForDensity(int id, int density, @Nullable Theme theme) {
        String key = stateKey(id, density, theme);
        Drawable.ConstantState state = constantStates.get(key);
        if (state != null) {
            Drawable cached = newStateDrawable(state, theme);
            if (cached != null) {
                return cached;
            }
            constantStates.remove(key);
        }
        Drawable drawable = super.getDrawableForDensity(id, density, theme);
        if (drawable == null && density != 0) {
            // A resource often exists only in the default bucket. Android returns null for a
            // missing density-specific entry; callers then set ImageView.setImageDrawable(null)
            // and the icon vanishes. Always fall back to the density-0 lookup via super
            // (super.* never re-enters this wrapper's resolution chain).
            drawable = super.getDrawableForDensity(id, 0, theme);
        }
        if (drawable == null) {
            logProblemOnce("original|" + id, "no drawable at all for '" + nameOf(id)
                    + "' (id=" + hex(id) + "); the icon will be blank");
            return null;
        }
        Drawable.ConstantState loaded = drawable.getConstantState();
        if (loaded == null || loaded.canApplyTheme()) {
            // The framework already hands out a fresh instance from its own state cache;
            // mutating here could detach the theme attributes resolved by the caller.
            return drawable;
        }
        constantStates.put(key, loaded);
        Drawable result = newStateDrawable(loaded, theme);
        return result != null ? result : drawable;
    }

    @Nullable
    private Drawable newStateDrawable(Drawable.ConstantState state, @Nullable Theme theme) {
        try {
            Drawable drawable = theme == null ? state.newDrawable(this) : state.newDrawable(this, theme);
            if (drawable == null) {
                return null;
            }
            // A state instantiated without valid bounds renders nothing; reject it so the
            // caller re-loads a fresh drawable instead of handing out a blank one.
            if (drawable.getIntrinsicWidth() <= 0 && drawable.getBounds().width() <= 0) {
                return null;
            }
            // Never hand out the shared instance: callers apply colour filters and bounds.
            Drawable mutated = drawable.mutate();
            if (mutated == null) {
                return null;
            }
            if (mutated instanceof android.graphics.drawable.BitmapDrawable) {
                Bitmap bitmap = ((android.graphics.drawable.BitmapDrawable) mutated).getBitmap();
                if (bitmap == null || bitmap.isRecycled()) {
                    return null;
                }
            }
            return mutated;
        } catch (Throwable e) {
            FileLog.e("IconsResources: cannot instantiate cached drawable state", e);
            return null;
        }
    }

    private String stateKey(int id, int density, @Nullable Theme theme) {
        Configuration c = getConfiguration();
        return "" + id + '|' + density
                + '|' + (theme == null ? 0 : System.identityHashCode(theme))
                + '|' + c.densityDpi + '|' + c.uiMode + '|' + c.screenLayout + '|' + c.locale;
    }

    private int getConversion(int icon) {
        // Read the setting live: it can change while the activity is running.
        try {
            int iconsType = NaConfig.INSTANCE.getIconReplacements().Int();
            return BaseIconPacks.getConversion(icon, iconsType);
        } catch (Throwable ignored) {
            return icon;
        }
    }
}
