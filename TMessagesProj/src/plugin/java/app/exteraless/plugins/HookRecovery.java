package app.exteraless.plugins;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

/**
 * Crash recovery for native Java hooks.
 *
 * <p>A broken hook runtime can crash the app on every startup. After two failed
 * initializations hooks are disabled until the user retries them explicitly from
 * the plugin engine settings.</p>
 */
public final class HookRecovery {

    private static final String PREFS = "hihigram_hook_recovery";
    private static final String KEY_STRIKES = "strikes";
    private static final String KEY_BROKEN = "broken";
    private static final int MAX_STRIKES = 2;

    private HookRecovery() {
    }

    private static SharedPreferences prefs() {
        Context context = ApplicationLoader.applicationContext;
        return context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean hooksAllowed() {
        SharedPreferences p = prefs();
        return p == null || !p.getBoolean(KEY_BROKEN, false);
    }

    public static void onHookFailure(Throwable error) {
        SharedPreferences p = prefs();
        if (p == null) {
            return;
        }
        int strikes = p.getInt(KEY_STRIKES, 0) + 1;
        SharedPreferences.Editor editor = p.edit().putInt(KEY_STRIKES, strikes);
        if (strikes >= MAX_STRIKES) {
            editor.putBoolean(KEY_BROKEN, true);
            FileLog.e("Native hooks disabled after " + strikes + " failed initializations", error);
        }
        editor.apply();
    }

    public static void onHookSuccess() {
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putInt(KEY_STRIKES, 0).apply();
        }
    }

    public static void retryHooks() {
        SharedPreferences p = prefs();
        if (p != null) {
            p.edit().putBoolean(KEY_BROKEN, false).putInt(KEY_STRIKES, 0).apply();
        }
    }

    public static boolean isBroken() {
        SharedPreferences p = prefs();
        return p != null && p.getBoolean(KEY_BROKEN, false);
    }
}
