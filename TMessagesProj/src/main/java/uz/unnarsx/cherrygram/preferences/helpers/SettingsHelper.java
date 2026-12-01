/**
 * Minimal stub of Cherrygram SettingsHelper for Hihigram compile.
 * Maps asCustomWithBackground to the local UItem.asCustom helper.
 */
package uz.unnarsx.cherrygram.preferences.helpers;

import android.view.View;

import org.telegram.ui.Components.UItem;

public class SettingsHelper {

    public static UItem asCustomWithBackground(int id, View view) {
        return UItem.asCustom(id, view);
    }

    public static UItem asCustomWithBackground(View view) {
        return UItem.asCustom(view);
    }

    public static UItem asCustomWithBackground(View view, int heightDp) {
        return UItem.asCustom(view, heightDp);
    }

    public static UItem asCustomWithBackground(int id, View view, int heightDp) {
        UItem item = UItem.asCustom(id, view);
        item.intValue = heightDp;
        return item;
    }
}
