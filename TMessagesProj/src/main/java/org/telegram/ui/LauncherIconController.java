package org.telegram.ui;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.R;

public class LauncherIconController {
    // Disabled by default; an existing launcher override can keep one active across an update.
    private static final String[] RETIRED_ALIASES = {
            "DefaultIcon", "GoogleIcon", "ColorfulIcon", "DarkGreenIcon", "NeonIcon", "NielloIcon", "BlueIcon", "DarkBlueIcon", "BlurBlueIcon", "ImprintIcon"
    };

    public static void tryFixLauncherIconIfNeeded() {
        Context ctx = ApplicationLoader.applicationContext;
        PackageManager pm = ctx.getPackageManager();
        LauncherIcon selectedIcon = null;
        int enabledIcons = 0;
        for (LauncherIcon icon : LauncherIcon.values()) {
            int state = pm.getComponentEnabledSetting(icon.getComponentName(ctx));
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                // Preserve an explicitly chosen icon when a new default alias is added on upgrade.
                selectedIcon = icon;
            }
            if (isEnabled(icon, state)) {
                enabledIcons++;
            }
        }

        // Duet is only selectable when Canary owns the default slot.
        if (selectedIcon == null || !BuildConfig.CANARY && selectedIcon == LauncherIcon.DUET) {
            selectedIcon = LauncherIcon.HIHIGRAM;
        }
        if (enabledIcons != 1) {
            setIcon(selectedIcon);
        }
        // Restore a visible launcher before retiring the previous entry.
        for (String key : RETIRED_ALIASES) {
            ComponentName component = new ComponentName(ctx.getPackageName(), "org.telegram.messenger." + key);
            if (pm.getComponentEnabledSetting(component) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
            }
        }
    }

    public static boolean isEnabled(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        int state = ctx.getPackageManager().getComponentEnabledSetting(icon.getComponentName(ctx));
        return isEnabled(icon, state);
    }

    private static boolean isEnabled(LauncherIcon icon, int state) {
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && icon == LauncherIcon.HIHIGRAM;
    }

    public static void setIcon(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        PackageManager pm = ctx.getPackageManager();
        // Keep a launcher entry available throughout the switch.
        int state = icon == LauncherIcon.HIHIGRAM ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT : PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        pm.setComponentEnabledSetting(icon.getComponentName(ctx), state, PackageManager.DONT_KILL_APP);
        for (LauncherIcon i : LauncherIcon.values()) {
            if (i != icon && isEnabled(i)) {
                pm.setComponentEnabledSetting(i.getComponentName(ctx), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            }
        }
    }

    public enum LauncherIcon {
        HIHIGRAM("HihigramIcon", R.drawable.ic_launcher_hihigram_background, R.drawable.ic_launcher_hihigram_foreground, R.string.AppIconHihigram),
        GOOGLE2026("Google2026Icon", R.drawable.ic_launcher_nagram_google2026_background, R.drawable.ic_launcher_nagram_google2026_foreground, R.string.AppIconGoogle2026),
        MONET("MonetIcon", R.drawable.ic_launcher_nagram_monet_background, R.drawable.ic_launcher_nagram_monet_foreground, R.string.AppIconMonet),
        BRAND("DarkBlueIcon", BuildConfig.CANARY ? R.drawable.nxf_canary_bg : R.drawable.nxf_azure_bg,
                R.drawable.nxf_duet_fg,
                BuildConfig.CANARY ? R.string.AppIconCanary : R.string.AppIconOriginal),
        DUET("DuetIcon", R.drawable.nxf_azure_bg, R.drawable.nxf_duet_fg, R.string.AppIconOriginal),
        FOLD("FoldIcon", R.drawable.nxf_fold_bg, R.drawable.nxf_fold_fg, R.string.AppIconFold),
        LOOP("LoopIcon", R.color.nxf_loop_bg, R.drawable.nxf_loop_fg, R.string.AppIconLoop),
        SWALLOW("SwallowIcon", R.color.nxf_swallow_bg, R.drawable.nxf_swallow_fg, R.string.AppIconSwallow),
        COURIER("CourierIcon", R.color.nxf_courier_bg, R.drawable.nxf_courier_fg, R.string.AppIconCourier),
        TYPE("TypeIcon", R.color.nxf_type_bg, R.drawable.nxf_type_fg, R.string.AppIconType),
        TELEGRAM("TelegramIcon", R.drawable.icon_background, R.mipmap.icon_foreground, R.string.AppIconTelegram),
        VINTAGE("VintageIcon", R.drawable.icon_6_background_sa, R.mipmap.icon_6_foreground_sa, R.string.AppIconVintage),
        AQUA("AquaIcon", R.drawable.icon_4_background_sa, R.mipmap.icon_foreground_sa, R.string.AppIconAqua),
        PREMIUM("PremiumIcon", R.drawable.icon_3_background_sa, R.mipmap.icon_3_foreground_sa, R.string.AppIconPremium),
        TURBO("TurboIcon", R.drawable.icon_5_background_sa, R.mipmap.icon_5_foreground_sa, R.string.AppIconTurbo),
        NOX("NoxIcon", R.mipmap.icon_2_background_sa, R.mipmap.icon_foreground_sa, R.string.AppIconNox),
        TIKTOK("TikTokIcon", R.drawable.ic_launcher_tiktok_background, R.drawable.ic_launcher_tiktok_foreground, R.string.AppIconTikTok);

        public final String key;
        public final int background;
        public final int foreground;
        public final int title;
        public final boolean premium;

        private ComponentName componentName;

        public ComponentName getComponentName(Context ctx) {
            if (componentName == null) {
                componentName = new ComponentName(ctx.getPackageName(), "org.telegram.messenger." + key);
            }
            return componentName;
        }

        LauncherIcon(String key, int background, int foreground, int title) {
            this(key, background, foreground, title, false);
        }

        LauncherIcon(String key, int background, int foreground, int title, boolean premium) {
            this.key = key;
            this.background = background;
            this.foreground = foreground;
            this.title = title;
            this.premium = premium;
        }
    }
}
