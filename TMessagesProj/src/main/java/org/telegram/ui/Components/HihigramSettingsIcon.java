package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

import tw.nekomimi.nekogram.helpers.MonetHelper;

/** Hihigram-branded replacement for the settings gear, with a Monet-aware background. */
public final class HihigramSettingsIcon {

    private HihigramSettingsIcon() {
    }

    public static Drawable create(Theme.ResourcesProvider resourcesProvider) {
        final Context context = ApplicationLoader.applicationContext;
        final int background = Theme.isCurrentThemeMonet()
                ? MonetHelper.getColor("a1_200")
                : Color.rgb(200, 238, 217);

        final GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(background);

        final Drawable logo = ContextCompat.getDrawable(context, R.drawable.ic_launcher_hihigram_foreground);
        if (logo == null) {
            return circle;
        }
        final Drawable foreground = logo.mutate();
        foreground.setTint(Theme.getColor(Theme.key_actionBarDefaultTitle, resourcesProvider));

        final int inset = AndroidUtilities.dp(3);
        final LayerDrawable drawable = new LayerDrawable(new Drawable[]{circle, foreground});
        drawable.setLayerInset(1, inset, inset, inset, inset);
        return drawable;
    }
}
