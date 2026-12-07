package tw.nekomimi.nekogram.ui.cells;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.view.ViewCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;

public class HihigramSettingsHeaderCell extends LinearLayout {

    private final Theme.ResourcesProvider resourcesProvider;
    private final TextView titleView;
    private final TextView descriptionView;

    public HihigramSettingsHeaderCell(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setTag(RecyclerListView.TAG_NOT_SECTION);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setPadding(dp(24), dp(20), dp(24), dp(40));

        ImageView logoView = new ImageView(context);
        GradientDrawable logoBackground = new GradientDrawable();
        logoBackground.setShape(GradientDrawable.OVAL);
        logoBackground.setColor(Color.rgb(200, 238, 217));
        logoView.setBackground(logoBackground);
        logoView.setImageResource(R.drawable.ic_launcher_hihigram_foreground);
        logoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logoView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(logoView, LayoutHelper.createLinear(112, 112));

        titleView = new TextView(context);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setGravity(Gravity.CENTER);
        ViewCompat.setAccessibilityHeading(titleView, true);
        addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 20, 0, 0));

        descriptionView = new TextView(context);
        descriptionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        descriptionView.setGravity(Gravity.CENTER);
        addView(descriptionView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));
        updateColors();
    }

    public void updateColors() {
        titleView.setText("Hihigram " + BuildConfig.VERSION_NAME.split("-")[0]);
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        descriptionView.setText(getString(R.string.HihigramSettingsDescription));
        descriptionView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
    }
}
