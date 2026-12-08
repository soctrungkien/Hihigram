package xyz.nextalone.nagram.christmas;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;

/**
 * Single, touch-transparent overlay that can be added to any fragment root.
 * It owns the snowfall, fairy lights and the Santa-hat "Ghost" avatar badge.
 */
public class HihigramChristmasOverlay extends FrameLayout {

    private static final String TAG = "hihigram_christmas_overlay";

    private final HihigramChristmasSnowfallView snowfall;
    private final HihigramChristmasLightsView lights;
    private final View ghostBadge;
    private final Theme.ResourcesProvider provider;
    private boolean preview;

    public HihigramChristmasOverlay(Context context, Theme.ResourcesProvider provider, boolean preview) {
        super(context);
        this.provider = provider;
        this.preview = preview;
        setTag(TAG);
        setClickable(false);
        setFocusable(false);

        snowfall = new HihigramChristmasSnowfallView(context);
        snowfall.setup(provider, preview);
        addView(snowfall, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        lights = new HihigramChristmasLightsView(context);
        lights.setup(provider, preview);
        LayoutParams lightsParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP);
        lightsParams.topMargin = dp(56);
        addView(lights, lightsParams);

        ghostBadge = createGhostBadge(context, provider);
        addView(ghostBadge);

        refresh(preview);
    }

    private View createGhostBadge(Context context, Theme.ResourcesProvider provider) {
        FrameLayout badge = new FrameLayout(context);
        badge.setClickable(false);
        int size = dp(30);

        ImageView ghost = new ImageView(context);
        ghost.setImageResource(R.drawable.ayu_ghost);
        ghost.setColorFilter(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, provider));
        ghost.setAlpha(0.75f);
        badge.addView(ghost, new LayoutParams(size, size, Gravity.CENTER));

        ImageView hat = new ImageView(context);
        hat.setImageResource(R.drawable.hihigram_christmas_santa_hat);
        hat.setRotation(-12f);
        badge.addView(hat, new LayoutParams(dp(22), dp(22), Gravity.TOP | Gravity.END));

        FrameLayout.LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        params.setMargins(dp(6), dp(6), dp(10), dp(76));
        badge.setLayoutParams(params);
        return badge;
    }

    /** Attach once per root; a previous overlay is removed so toggles never stack views. */
    public static HihigramChristmasOverlay attach(ViewGroup root, Theme.ResourcesProvider provider, boolean preview) {
        if (root == null) {
            return null;
        }
        View previous = root.findViewWithTag(TAG);
        if (previous != null) {
            root.removeView(previous);
        }
        if (!preview && !HihigramChristmasTheme.areEffectsEnabled()) {
            return null;
        }
        HihigramChristmasOverlay overlay = new HihigramChristmasOverlay(root.getContext(), provider, preview);
        ViewGroup.LayoutParams params = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        params.width = LayoutParams.MATCH_PARENT;
        params.height = LayoutParams.MATCH_PARENT;
        root.addView(overlay, params);
        return overlay;
    }

    public void refresh(boolean preview) {
        this.preview = preview;
        boolean active = preview || HihigramChristmasTheme.areEffectsEnabled();
        setVisibility(active ? VISIBLE : GONE);
        snowfall.setup(provider, preview);
        lights.setup(provider, preview);
        ghostBadge.setVisibility(active ? VISIBLE : GONE);
    }

    public void setPreview(boolean preview) {
        refresh(preview);
    }

    public boolean isPreview() {
        return preview;
    }
}
