/**
 * Minimal stub of Cherrygram Crashlytics helper for Hihigram compile.
 */
package uz.unnarsx.cherrygram.core.firebase.crashlytics;

import android.app.Activity;

import org.telegram.ui.ActionBar.BottomSheet;

public class Crashlytics {

    public static void sendCrashLogs(Activity activity, BottomSheet sheet) {
        if (sheet != null) {
            sheet.dismiss();
        }
    }

    public static void deleteCrashLogs() {
        // no-op
    }
}
