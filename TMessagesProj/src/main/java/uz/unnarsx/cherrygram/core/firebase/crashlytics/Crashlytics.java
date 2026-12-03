/**
 * Cherrygram Crashlytics helper (Hihigram build).
 *
 * Хранит только признак "в прошлом запуске было реальное падение",
 * чтобы экран "App crashed" не показывался на каждый старт приложения.
 */
package uz.unnarsx.cherrygram.core.firebase.crashlytics;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.Log;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.ActionBar.BottomSheet;

public class Crashlytics {

    private static final String PREFS_NAME = "crashlytics";
    private static final String KEY_PENDING_CRASH = "pending_crash";

    private static SharedPreferences getPrefs() {
        final Context context = ApplicationLoader.applicationContext;
        if (context == null) {
            return null;
        }
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Вызывается из uncaught-exception хендлера, т.е. только при реальном падении.
     * commit(), а не apply(): процесс умирает сразу после этого вызова.
     */
    @SuppressWarnings("ApplySharedPref")
    public static void markCrash(Throwable error) {
        try {
            final SharedPreferences prefs = getPrefs();
            if (prefs == null) {
                return;
            }
            final String stackTrace = error == null ? "" : Log.getStackTraceString(error);
            prefs.edit().putString(KEY_PENDING_CRASH, stackTrace).commit();
        } catch (Throwable ignore) {
        }
    }

    public static boolean hasCrashLogs() {
        try {
            final SharedPreferences prefs = getPrefs();
            return prefs != null && !TextUtils.isEmpty(prefs.getString(KEY_PENDING_CRASH, null));
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static void sendCrashLogs(Activity activity, BottomSheet sheet) {
        if (sheet != null) {
            sheet.dismiss();
        }
        deleteCrashLogs();
    }

    public static void deleteCrashLogs() {
        try {
            final SharedPreferences prefs = getPrefs();
            if (prefs != null) {
                prefs.edit().remove(KEY_PENDING_CRASH).apply();
            }
        } catch (Throwable ignore) {
        }
    }
}
