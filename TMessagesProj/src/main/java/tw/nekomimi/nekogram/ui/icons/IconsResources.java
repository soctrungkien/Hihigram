package tw.nekomimi.nekogram.ui.icons;

import android.annotation.SuppressLint;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;

import androidx.annotation.Nullable;

import xyz.nextalone.nagram.NaConfig;

@SuppressLint("UseCompatLoadingForDrawables")
public class IconsResources extends Resources {

    public static final int ICON_REPLACE_SOLAR = 1;
    public static final int ICON_REPLACE_REMIX = 2;
    private int _iconsType = -1;

    public IconsResources(Resources resources) {
        super(resources.getAssets(), resources.getDisplayMetrics(), resources.getConfiguration());
    }

    @Override
    public Drawable getDrawable(int id) throws NotFoundException {
        Drawable fromPack = fromPack(id, 0);
        if (fromPack != null) {
            return fromPack;
        }
        try {
            return super.getDrawable(getConversion(id), null);
        } catch (NotFoundException e) {
            return super.getDrawable(id, null);
        }
    }

    @Override
    public Drawable getDrawable(int id, @Nullable Theme theme) throws NotFoundException {
        Drawable fromPack = fromPack(id, 0);
        if (fromPack != null) {
            return fromPack;
        }
        try {
            return super.getDrawable(getConversion(id), theme);
        } catch (NotFoundException e) {
            return super.getDrawable(id, theme);
        }
    }

    @Nullable
    @Override
    public Drawable getDrawableForDensity(int id, int density, @Nullable Theme theme) {
        Drawable fromPack = fromPack(id, density);
        if (fromPack != null) {
            return fromPack;
        }
        try {
            return super.getDrawableForDensity(getConversion(id), density, theme);
        } catch (NotFoundException e) {
            return super.getDrawableForDensity(id, density, theme);
        }
    }

    @Nullable
    @Override
    public Drawable getDrawableForDensity(int id, int density) throws NotFoundException {
        Drawable fromPack = fromPack(id, density);
        if (fromPack != null) {
            return fromPack;
        }
        try {
            return super.getDrawableForDensity(getConversion(id), density, null);
        } catch (NotFoundException e) {
            return super.getDrawableForDensity(id, density, null);
        }
    }

    private Drawable fromPack(int id, int density) {
        try {
            return IconPackManager.getInstance().getDrawable(getResourceEntryName(id), density);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private int getConversion(int icon) {
        return getConversion(icon, -1);
    }

    private int getConversion(int icon, int forcedIconsType) {
        if (_iconsType == -1) {
            _iconsType = NaConfig.INSTANCE.getIconReplacements().Int();
        }

        int consideredIconsType = forcedIconsType == -1 ? _iconsType : forcedIconsType;

        return BaseIconPacks.getConversion(icon, consideredIconsType);
    }
}
