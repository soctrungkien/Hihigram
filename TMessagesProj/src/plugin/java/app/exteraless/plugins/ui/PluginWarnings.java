package app.exteraless.plugins.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import java.util.List;

/** Shared warning boxes for the plugin permission screens. */
public final class PluginWarnings {

    private PluginWarnings() {
    }

    public static View createObfuscationWarning(Context context, List<String> evidence) {
        return createWarningBox(context,
                LocaleController.getString(R.string.HihigramPluginObfuscatedTitle),
                LocaleController.getString(R.string.HihigramPluginObfuscatedInfo),
                evidence == null || evidence.isEmpty() ? null
                        : LocaleController.formatString(R.string.HihigramPluginObfuscatedEvidence,
                                TextUtils.join(", ", evidence)));
    }

    public static View createWarningBox(Context context, CharSequence titleText,
                                        CharSequence infoText, CharSequence footText) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(10),
                AndroidUtilities.dp(12), AndroidUtilities.dp(10));
        box.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(10),
                ColorUtils.setAlphaComponent(Theme.getColor(Theme.key_text_RedBold), 30)));

        TextView title = new TextView(context);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(Theme.getColor(Theme.key_text_RedBold));
        title.setText(titleText);
        box.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,
                LayoutHelper.WRAP_CONTENT));

        TextView info = new TextView(context);
        info.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        info.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        info.setText(infoText);
        box.addView(info, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,
                LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));

        if (!TextUtils.isEmpty(footText)) {
            TextView foot = new TextView(context);
            foot.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            foot.setTextColor(Theme.getColor(Theme.key_dialogTextGray2));
            foot.setText(footText);
            box.addView(foot, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,
                    LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0));
        }
        return box;
    }
}
