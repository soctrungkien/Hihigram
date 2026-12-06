package com.exteragram.messenger.plugins;

import android.content.Context;
import android.content.res.Configuration;

import androidx.annotation.StringRes;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;

import java.util.Locale;

/**
 * Strings owned by the plugin integration. Telegram's binary-string generator has an
 * explicit file allowlist, so dedicated resource files must not be read by hash alone.
 * Use the app-selected locale (not necessarily the Android system locale).
 */
public final class PluginStrings {
    private static Context localizedContext;
    private static Locale localizedLocale;

    private PluginStrings() {
    }

    public static synchronized String get(@StringRes int resource) {
        Context context = ApplicationLoader.applicationContext;
        Locale locale = LocaleController.getInstance().getCurrentLocale();
        if (locale == null) {
            locale = Locale.ENGLISH;
        }
        if (localizedContext == null || !locale.equals(localizedLocale)) {
            Configuration configuration = new Configuration(context.getResources().getConfiguration());
            configuration.setLocale(locale);
            localizedContext = context.createConfigurationContext(configuration);
            localizedLocale = locale;
        }
        return localizedContext.getString(resource);
    }

    public static String format(@StringRes int resource, Object... args) {
        Locale locale = LocaleController.getInstance().getCurrentLocale();
        return String.format(locale != null ? locale : Locale.ENGLISH, get(resource), args);
    }

    /** EN has singular/other; VI uses other. Other languages fall back to the EN resources. */
    public static String plural(int count, @StringRes int one, @StringRes int other) {
        Locale locale = LocaleController.getInstance().getCurrentLocale();
        boolean singular = count == 1 && (locale == null || !"vi".equals(locale.getLanguage()));
        return format(singular ? one : other, count);
    }
}
