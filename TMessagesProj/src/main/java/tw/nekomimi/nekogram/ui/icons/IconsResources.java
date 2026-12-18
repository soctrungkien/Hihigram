package tw.nekomimi.nekogram.ui.icons;

import android.annotation.SuppressLint;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

import androidx.annotation.Nullable;

import org.telegram.messenger.FileLog;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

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
 * The chain is resolved once per request. The builtin set is looked up through
 * {@link #getOriginalDrawableForDensity(int, int, Theme)}, which goes straight to
 * {@code Resources}, so a converted icon is never fed back into this chain.
 *
 * <p>{@link #wrap(Resources)} lets code that receives an arbitrary Context (a service,
 * a widget, the application context, a secondary activity) get the same chain instead of
 * bypassing it. It returns the argument unchanged when it already is an
 * {@code IconsResources}, so a request is never resolved twice.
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

    private final LruCache<Long, Drawable.ConstantState> constantStates = new LruCache<>(300);
    private final Map<Integer, String> resourceNames = new HashMap<>();

    public IconsResources(Resources resources) {
        super(resources.getAssets(), resources.getDisplayMetrics(), resources.getConfiguration());
    }

    /**
     * Returns {@code resources} itself if it already applies the icon chain, otherwise a
     * cached {@link IconsResources} over it. Never returns null for non-null input.
     */
    public static Resources wrap(Resources resources) {
        if (resources == null || resources instanceof IconsResources) {
            return resources;
        }
        try {
            synchronized (WRAPPED) {
                IconsResources wrapped = WRAPPED.get(resources);
                // A cached wrapper keeps the configuration it was built with; rebuild it
                // when the base resources changed (locale, layout direction, density).
                if (wrapped != null && !wrapped.getConfiguration().equals(resources.getConfiguration())) {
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
            } catch (NotFoundException ignored) {
                // The builtin mapping points nowhere: fall through to the original icon.
            }
        }

        return getOriginalDrawableForDensity(id, density, theme);
    }

    /**
     * First layer: an imported .icons pack. Returns null when no active pack has this icon.
     */
    @Nullable
    private Drawable fromPack(int id, int mapped, int density, @Nullable Theme theme) {
        try {
            String name = resourceNames.get(id);
            if (name == null) {
                name = getResourceEntryName(id);
                resourceNames.put(id, name);
            }
            IconPackManager manager = IconPackManager.getInstance();
            if (!manager.hasIcon(name)) {
                return null;
            }
            // Size the replacement like the icon it overlays (builtin variant if selected).
            int width = 0;
            int height = 0;
            try {
                Drawable base = getOriginalDrawableForDensity(mapped, density, theme);
                if (base != null) {
                    width = base.getIntrinsicWidth();
                    height = base.getIntrinsicHeight();
                }
            } catch (Throwable ignored) {
                // No size hint: the manager falls back to the bitmap's own size.
            }
            return manager.getDrawable(this, name, density, width, height);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Original Telegram drawable with the builtin Nagram XF icon set applied, but without
     * user packs. This is the terminal lookup: {@code super.getDrawableForDensity} does not
     * call back into the overridden methods (unlike {@code super.getDrawable}, which would
     * dispatch to {@link #getDrawableForDensity(int, int, Theme)} and start the chain again).
     */
    @Nullable
    public Drawable getOriginalDrawableForDensity(int id, int density, @Nullable Theme theme) {
        long key = ((long) id << 32) | (density & 0xffffffffL);
        Drawable.ConstantState state = constantStates.get(key);
        if (state != null) {
            return state.newDrawable(this).mutate();
        }
        Drawable drawable = super.getDrawableForDensity(id, density, theme);
        Drawable.ConstantState loaded = drawable != null ? drawable.getConstantState() : null;
        if (loaded == null || loaded.canApplyTheme()) {
            return drawable;
        }
        constantStates.put(key, loaded);
        return loaded.newDrawable(this).mutate();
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
