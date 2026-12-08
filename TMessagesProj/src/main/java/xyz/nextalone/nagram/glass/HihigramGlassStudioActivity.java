package xyz.nextalone.nagram.glass;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Cells.SlideIntChooseView;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SectionsScrollView;
import org.telegram.ui.Components.blur3.RenderNodeWithHash;
import org.telegram.ui.Components.blur3.capture.IBlur3Hash;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.utils.glass.GlassSettings;
import org.telegram.utils.glass.source.GlassSourceColor;
import org.telegram.utils.glass.source.GlassSourceEmpty;
import org.telegram.utils.glass.source.GlassSourceRenderNode;

import tw.nekomimi.nekogram.config.ConfigItem;
import xyz.nextalone.nagram.NaConfig;

/** Settings screen for the Liquid Glass Studio: mode, presets, seven live sliders and a preview. */
public final class HihigramGlassStudioActivity extends BaseFragment {

    private SectionsScrollView scrollView;
    private PreviewLayout previewLayout;
    private BlurredBackgroundDrawable previewDrawable;
    private GlassSourceRenderNode previewNode;
    private PreviewRenderer previewRenderer;
    private TextSettingsCell modeCell;
    private TextSettingsCell presetCell;

    private static final int SLIDER_COUNT = 7;
    private static final int FORMAT_PERCENT = 0;
    private static final int FORMAT_INDEX = 1;

    private final ConfigItem[] sliderConfigs = new ConfigItem[SLIDER_COUNT];
    private final SlideIntChooseView[] sliderViews = new SlideIntChooseView[SLIDER_COUNT];
    private final int[] sliderMin = new int[SLIDER_COUNT];
    private final int[] sliderMax = new int[SLIDER_COUNT];
    private final int[] sliderFormat = new int[SLIDER_COUNT];

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    @SuppressLint("NewApi")
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setTitle(getString(R.string.HihigramGlassStudio));
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        final FrameLayout root = new FrameLayout(context);
        fragmentView = root;
        ThemeBind.backgroundColor(root, Theme.key_windowBackgroundGray, getResourceProvider());

        final SectionsScrollView.SectionsLinearLayout content = new SectionsScrollView.SectionsLinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        scrollView = new SectionsScrollView(context, content, getResourceProvider());
        scrollView.setDrawBackground(true);
        scrollView.setFillViewport(true);
        root.addView(scrollView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        scrollView.addView(content, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        addInfo(content, HihigramGlassStudio.isSupported()
                ? R.string.HihigramGlassStudioIntro
                : R.string.HihigramGlassStudioUnsupported);

        addPreview(content);

        modeCell = addSelectRow(content, R.string.HihigramGlassMode, () -> {
            final String[] items = localized(HihigramGlassStudio.modeKeys());
            showChoice(getString(R.string.HihigramGlassMode), items, HihigramGlassStudio.getMode(), index -> {
                HihigramGlassStudio.setMode(index);
                updateControls();
                refreshPreview();
            });
        });
        presetCell = addSelectRow(content, R.string.HihigramGlassPreset, () -> {
            final String[] items = localized(HihigramGlassStudio.presetKeys());
            showChoice(getString(R.string.HihigramGlassPreset), items, HihigramGlassStudio.getPreset(), index -> {
                HihigramGlassStudio.applyPreset(index);
                syncSlidersFromConfig();
                refreshPreview();
            });
        });

        addInfo(content, R.string.HihigramGlassStudioLimits);

        final LinearLayout slidersCard = new LinearLayout(context);
        slidersCard.setOrientation(LinearLayout.VERTICAL);
        ThemeBind.backgroundColor(slidersCard, Theme.key_windowBackgroundWhite, getResourceProvider());
        content.addView(slidersCard, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        addSlider(slidersCard, R.string.HihigramGlassTintOpacity, R.string.HihigramGlassTintOpacityDesc,
                NaConfig.INSTANCE.getHihigramGlassTintOpacity(), 0, 100, FORMAT_PERCENT);
        addSlider(slidersCard, R.string.HihigramGlassBubbleOpacity, R.string.HihigramGlassBubbleOpacityDesc,
                NaConfig.INSTANCE.getHihigramGlassBubbleOpacity(), 0, 100, FORMAT_PERCENT);
        addSlider(slidersCard, R.string.HihigramGlassRefraction, R.string.HihigramGlassRefractionDesc,
                NaConfig.INSTANCE.getHihigramGlassRefraction(), 0, 100, FORMAT_PERCENT);
        addSlider(slidersCard, R.string.HihigramGlassEdgeThickness, R.string.HihigramGlassEdgeThicknessDesc,
                NaConfig.INSTANCE.getHihigramGlassEdgeThickness(), 0, 100, FORMAT_PERCENT);
        addSlider(slidersCard, R.string.HihigramGlassRefractiveIndex, R.string.HihigramGlassRefractiveIndexDesc,
                NaConfig.INSTANCE.getHihigramGlassRefractiveIndex(), 100, 200, FORMAT_INDEX);
        addSlider(slidersCard, R.string.HihigramGlassDispersion, R.string.HihigramGlassDispersionDesc,
                NaConfig.INSTANCE.getHihigramGlassDispersion(), 0, 100, FORMAT_PERCENT);
        addSlider(slidersCard, R.string.HihigramGlassSurfaceExpansion, R.string.HihigramGlassSurfaceExpansionDesc,
                NaConfig.INSTANCE.getHihigramGlassSurfaceExpansion(), 0, 100, FORMAT_PERCENT);

        updateControls();
        refreshPreview();
        return root;
    }

    @Override
    protected SectionsScrollView getScrollViewForSimpleGlass() {
        return scrollView;
    }

    private String[] localized(String[] keys) {
        final String[] items = new String[keys.length];
        for (int i = 0; i < keys.length; i++) {
            items[i] = getString(keys[i]);
        }
        return items;
    }

    private void addInfo(LinearLayout content, int textRes) {
        final TextInfoPrivacyCell cell = new TextInfoPrivacyCell(content.getContext(), getResourceProvider());
        cell.setText(getString(textRes));
        cell.setTag(RecyclerListView.TAG_NOT_SECTION);
        content.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
    }

    private TextSettingsCell addSelectRow(LinearLayout content, int titleRes, Runnable onClick) {
        final TextSettingsCell cell = new TextSettingsCell(content.getContext(), getResourceProvider());
        ThemeBind.backgroundColor(cell, Theme.key_windowBackgroundWhite, getResourceProvider());
        cell.setTextAndValue(getString(titleRes), "", true);
        cell.setOnClickListener(v -> onClick.run());
        content.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return cell;
    }

    private void addSlider(LinearLayout card, int labelRes, int descRes, ConfigItem config,
                           int min, int max, int format) {
        final int index = sliderCount();
        sliderConfigs[index] = config;
        sliderMin[index] = min;
        sliderMax[index] = max;
        sliderFormat[index] = format;

        final Context context = card.getContext();
        final TextView label = new TextView(context);
        label.setText(getString(labelRes));
        label.setTextSize(14);
        label.setPadding(dp(16), dp(10), dp(16), 0);
        ThemeBind.textColor(label, Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
        card.addView(label, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        final SlideIntChooseView slider = new SlideIntChooseView(context, getResourceProvider());
        slider.setLabel(getString(labelRes));
        ThemeBind.backgroundColor(slider, Theme.key_windowBackgroundWhite, getResourceProvider());
        slider.set(config.Int(), SlideIntChooseView.Options.make(0, min, max, value -> formatValue(value, format)), value -> {
            HihigramGlassStudio.setParameter(config, value, min, max);
            updateControls();
            refreshPreview();
        });
        sliderViews[index] = slider;
        card.addView(slider, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        final TextInfoPrivacyCell desc = new TextInfoPrivacyCell(context, getResourceProvider());
        desc.setText(getString(descRes));
        desc.setTag(RecyclerListView.TAG_NOT_SECTION);
        card.addView(desc, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
    }

    private int sliderCount;

    private int sliderCount() {
        return sliderCount++;
    }

    private CharSequence formatValue(int value, int format) {
        return format == FORMAT_INDEX ? HihigramGlassStudio.formatIndex(value) : value + "%";
    }

    private void updateControls() {
        if (modeCell == null || presetCell == null) {
            return;
        }
        final String[] modes = localized(HihigramGlassStudio.modeKeys());
        final String[] presets = localized(HihigramGlassStudio.presetKeys());
        modeCell.setTextAndValue(getString(R.string.HihigramGlassMode), modes[HihigramGlassStudio.getMode()], true);
        presetCell.setTextAndValue(getString(R.string.HihigramGlassPreset), presets[HihigramGlassStudio.getPreset()], true);
        for (int i = 0; i < SLIDER_COUNT; i++) {
            if (sliderViews[i] != null) {
                sliderViews[i].updateTexts(sliderConfigs[i].Int(), false);
            }
        }
    }

    /** After a preset the seek bars must move too; keep their live callbacks. */
    private void syncSlidersFromConfig() {
        for (int i = 0; i < SLIDER_COUNT; i++) {
            if (sliderViews[i] == null) {
                continue;
            }
            final ConfigItem config = sliderConfigs[i];
            final int min = sliderMin[i];
            final int max = sliderMax[i];
            final int format = sliderFormat[i];
            sliderViews[i].set(config.Int(), SlideIntChooseView.Options.make(0, min, max, value -> formatValue(value, format)), value -> {
                HihigramGlassStudio.setParameter(config, value, min, max);
                updateControls();
                refreshPreview();
            });
        }
        updateControls();
    }

    private void addPreview(LinearLayout content) {
        final Context context = content.getContext();
        previewLayout = new PreviewLayout(context);
        ThemeBind.backgroundColor(previewLayout, Theme.key_windowBackgroundWhite, getResourceProvider());
        previewLayout.setTag(RecyclerListView.TAG_NOT_SECTION);

        final View backdrop = new View(context) {
            @Override
            protected void onDraw(Canvas canvas) {
                drawPattern(canvas, getWidth(), getHeight(), 0, 0);
            }
        };
        previewLayout.addView(backdrop, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        final View glassView = new View(context);
        previewLayout.setGlassView(glassView);
        previewLayout.addView(glassView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.CENTER, 28, 14, 28, 14));

        if (HihigramGlassStudio.isSupported()) {
            try {
                previewRenderer = new PreviewRenderer();
                previewNode = new GlassSourceRenderNode(GlassSourceEmpty.INSTANCE);
                previewNode.setupRenderer(previewRenderer);
                final GlassSourceColor staticSource = new GlassSourceColor();
                staticSource.setColor(Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider()));
                previewDrawable = new BlurredBackgroundDrawable(previewNode, previewNode, staticSource);
                previewDrawable.setLiquidGlassEffectAllowed();
                previewDrawable.setRadius(dp(20));
                previewDrawable.setColorProvider(new HihigramGlassStudio.TintColorProvider(previewColors(),
                        HihigramGlassStudio.Params.fromConfig().tintOpacity));
                glassView.setBackground(previewDrawable);
                previewLayout.setOnGlassLayout((left, top, width, height) -> {
                    previewRenderer.setArea(width, height, left, top);
                    previewNode.setSize(Math.max(1, width), Math.max(1, height));
                    previewNode.invalidateRenderer();
                });
            } catch (Throwable e) {
                org.telegram.messenger.FileLog.e(e);
                previewDrawable = null;
                glassView.setVisibility(View.GONE);
            }
        } else {
            glassView.setVisibility(View.GONE);
        }

        final TextView caption = new TextView(context);
        caption.setText(getString(R.string.HihigramGlassStudioPreview));
        caption.setTextSize(13);
        caption.setPadding(dp(12), dp(8), dp(12), dp(10));
        ThemeBind.textColor(caption, Theme.key_windowBackgroundWhiteGrayText2, getResourceProvider());
        previewLayout.addView(caption, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));

        content.addView(previewLayout, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 188));
    }

    private BlurredBackgroundColorProvider previewColors() {
        return new BlurredBackgroundColorProvider() {
            @Override
            public int getShadowColor() {
                return 0x33000000;
            }

            @Override
            public int getBackgroundColor() {
                return Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider());
            }

            @Override
            public int getStrokeColorTop() {
                return 0x33ffffff;
            }

            @Override
            public int getStrokeColorBottom() {
                return 0x11000000;
            }

            @Override
            public float getShadowRadiusOverride() {
                return dp(4);
            }

            @Override
            public float getShadowDyOverride() {
                return dp(1);
            }
        };
    }

    @SuppressLint("NewApi")
    private void refreshPreview() {
        if (previewDrawable == null || !HihigramGlassStudio.isSupported()) {
            return;
        }
        try {
            final HihigramGlassStudio.Params params = HihigramGlassStudio.Params.fromConfig();
            HihigramGlassStudio.applyToDrawable(previewDrawable, params);
            HihigramGlassStudio.applyPreviewOnly(previewDrawable, params);

            final int mode = HihigramGlassStudio.getMode();
            final boolean liquid = mode == HihigramGlassStudio.MODE_DEFAULT || mode == HihigramGlassStudio.MODE_ON;
            final boolean blur = liquid || mode == HihigramGlassStudio.MODE_OFF;
            previewDrawable.setGlassSettings(new GlassSettings(true, liquid));
            if (previewNode != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                previewNode.setBlur(blur ? dp(8) : 0);
            }
            previewDrawable.invalidateSelf();
        } catch (Throwable e) {
            org.telegram.messenger.FileLog.e(e);
        }
    }

    private void showChoice(String title, String[] items, int selected, IntCallback callback) {
        final Context context = getParentActivity();
        if (context == null) {
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(context, getResourceProvider());
        builder.setTitle(title);
        final LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        builder.setView(list);
        for (int i = 0; i < items.length; i++) {
            final RadioColorCell cell = new RadioColorCell(context, getResourceProvider());
            cell.setPadding(dp(4), 0, dp(4), 0);
            cell.setTag(i);
            cell.setCheckColor(Theme.getColor(Theme.key_radioBackground, getResourceProvider()),
                    Theme.getColor(Theme.key_dialogRadioBackgroundChecked, getResourceProvider()));
            cell.setTextAndValue(items[i], i == selected);
            cell.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, getResourceProvider()), 2));
            cell.setOnClickListener(v -> {
                callback.run((Integer) v.getTag());
                builder.getDismissRunnable().run();
            });
            list.addView(cell);
        }
        builder.setNegativeButton(getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    private interface IntCallback {
        void run(int index);
    }

    /** Pattern behind the glass: enough contrast and lines to make the refraction visible. */
    private static void drawPattern(Canvas canvas, int width, int height, float offsetX, float offsetY) {
        if (width <= 0 || height <= 0) {
            return;
        }
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, width, height,
                new int[]{Color.parseColor("#1B3A6B"), Color.parseColor("#4C6FD1"), Color.parseColor("#B65DA0"), Color.parseColor("#F0A05A")},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(null);

        paint.setColor(0x44ffffff);
        paint.setStrokeWidth(dp(6));
        final float step = Math.max(dp(36), width / 7f);
        for (float x = -height; x < width + height; x += step) {
            canvas.drawLine(x - offsetX, height - offsetY, x + height - offsetX, -offsetY, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x66ffffff);
        canvas.drawCircle(width * 0.24f - offsetX, height * 0.32f - offsetY, dp(26), paint);
        paint.setColor(0x55222222);
        canvas.drawCircle(width * 0.78f - offsetX, height * 0.68f - offsetY, dp(36), paint);
    }

    private static final class PreviewRenderer implements RenderNodeWithHash.Renderer {
        private int width, height, offsetX, offsetY;

        void setArea(int width, int height, int offsetX, int offsetY) {
            if (this.width != width || this.height != height || this.offsetX != offsetX || this.offsetY != offsetY) {
                this.width = width;
                this.height = height;
                this.offsetX = offsetX;
                this.offsetY = offsetY;
            }
        }

        @Override
        public void renderNodeUpdateDisplayList(Canvas canvas) {
            drawPattern(canvas, width, height, offsetX, offsetY);
        }

        @Override
        public void renderNodeCalculateHash(IBlur3Hash hash) {
            hash.add(width);
            hash.add(height);
            hash.add(offsetX);
            hash.add(offsetY);
        }
    }

    /** Positions the glass over the pattern and reports its area to the render node. */
    private static final class PreviewLayout extends FrameLayout {
        private View glassView;
        private OnGlassLayout listener;

        PreviewLayout(Context context) {
            super(context);
        }

        void setGlassView(View glassView) {
            this.glassView = glassView;
        }

        void setOnGlassLayout(OnGlassLayout listener) {
            this.listener = listener;
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            super.onLayout(changed, left, top, right, bottom);
            if (listener != null && glassView != null && glassView.getWidth() > 0 && glassView.getHeight() > 0) {
                listener.onGlassLayout(glassView.getLeft(), glassView.getTop(), glassView.getWidth(), glassView.getHeight());
            }
        }
    }

    private interface OnGlassLayout {
        void onGlassLayout(int left, int top, int width, int height);
    }
}
