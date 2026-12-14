package com.exteragram.messenger.plugins.ui.components;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Build;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.StrikethroughSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowInsetsCompat;

import com.exteragram.messenger.ExteraConfig;
import com.exteragram.messenger.ai.AiController;
import com.exteragram.messenger.ai.network.Client;
import com.exteragram.messenger.ai.network.GenerationCallback;
import com.exteragram.messenger.plugins.Plugin;
import com.exteragram.messenger.plugins.PluginStrings;
import com.exteragram.messenger.plugins.analyzer.PluginAnalyzer;
import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.PythonPluginsEngine;
import com.exteragram.messenger.plugins.ui.PluginSettingsTranslation;
import com.exteragram.messenger.utils.text.LocaleUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.BottomSheetWithRecyclerListView;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.CheckBox2;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;
import org.telegram.ui.Stories.recorder.HintView2;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import tw.nekomimi.nekogram.TextViewEffects;
import tw.nekomimi.nekogram.helpers.MessageHelper;

public class InstallPluginBottomSheet extends BottomSheetWithRecyclerListView {
    private static final int OPEN_FILE = 1;
    private static final int TRANSLATE = 2;

    private final List<View> rows = new ArrayList<>();
    private final java.util.LinkedHashMap<String, CheckBox2> permissionChecks = new java.util.LinkedHashMap<>();
    private final PluginSettingsTranslation translation = PluginSettingsTranslation.createSession();
    private final List<String> translatableTexts = new ArrayList<>(2);
    private final String originalTitle;
    private final String originalDescription;
    private final TextView titleView;
    private final TextViewEffects descriptionView;
    private final PluginTranslateButton translateButton;
    private final PluginTranslateButton expandedTranslateButton;
    private final ActionBarMenuItem expandedTranslateItem;
    private final LinearLayout headerActions;
    private final PluginSettingsTranslation.Listener translationListener = this::onTranslationChanged;
    private UniversalAdapter adapter;
    private boolean startingTranslation;
    private HintView2 currentHint;
    private String displayedDescription;
    private boolean enableAfterInstallation = false;
    private PluginAnalysisSection analysisSection;
    private PluginAnalyzer.Task analysisTask;
    private PluginAnalyzer.Result analysisResult;
    private boolean analysisReady;
    private boolean analysisIntegrityMatches;
    private boolean analysisAcknowledged;
    private boolean installing;
    private AtomicBoolean installationCancelled;
    private AlertDialog installationProgressDialog;
    private int analysisGeneration;

    @NonNull
    @Override
    protected WindowInsetsCompat onApplyWindowInsetsToRoot(@NonNull View view, @NonNull WindowInsetsCompat insets) {
        // Keep the footer above the system bars while the sheet draws behind them.
        processLegacyContainerInsets(insets.toWindowInsets());
        return WindowInsetsCompat.CONSUMED;
    }

    @Override
    public void onThemeColorsChanged() {
        super.onThemeColorsChanged();
        updateNavigationBarContrast();
    }

    private void updateNavigationBarContrast() {
        AndroidUtilities.setLightNavigationBar(this,
                AndroidUtilities.computePerceivedBrightness(getThemedColor(Theme.key_windowBackgroundGray)) >= .721f);
    }

    public InstallPluginBottomSheet(final BaseFragment fragment, final PluginsController.PluginValidationResult validationResult, final PluginInstallParams params) {
        super(fragment.getParentActivity(), fragment, new Params.Builder()
                .edgeToEdge(EdgeToEdge.V2)
                .stackFromEnd(true)
                .actionBarType(ActionBarType.FADING)
                .resourcesProvider(fragment.getResourceProvider())
                .build());
        Activity activity = fragment.getParentActivity();
        topPadding = 0.2f;
        setBackgroundColorKey(Theme.key_windowBackgroundGray);
        drawNavigationBar = true;
        drawDoubleNavigationBar = true;
        scrollNavBar = true;
        navBarColorKey = Theme.key_windowBackgroundGray;
        behindKeyboardColorKey = Theme.key_windowBackgroundGray;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getWindow().setNavigationBarDividerColor(Color.TRANSPARENT);
        }
        updateNavigationBarContrast();
        showShadow = false;
        ThemeBind.backgroundColor(actionBar, Theme.key_windowBackgroundGray, resourcesProvider);
        actionBar.setCastShadows(false);
        setApplyBottomPadding(false);
        actionBarIgnoreTouchEvents = true;
        actionBar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        recyclerListView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        recyclerListView.setItemAnimator(null);
        recyclerListView.setClipToPadding(false);
        recyclerListView.setPadding(backgroundPaddingLeft, 0, backgroundPaddingLeft, 0);

        originalTitle = validationResult.plugin.getName();
        originalDescription = validationResult.plugin.getDescription();
        if (!TextUtils.isEmpty(originalTitle)) {
            translatableTexts.add(originalTitle);
        }
        if (!TextUtils.isEmpty(originalDescription)) {
            translatableTexts.add(originalDescription);
        }
        updateTitle();

        final Plugin existingPlugin = validationResult != null && validationResult.plugin != null ? PluginsController.getInstance().plugins.get(validationResult.plugin.getId()) : null;
        final boolean updating = existingPlugin != null;

        FrameLayout root = new FrameLayout(activity);
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        root.addView(content, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        if (validationResult.plugin.getPack() != null && validationResult.plugin.getIndex() >= 0) {
            BackupImageView imageView = new BackupImageView(activity);
            imageView.setRoundRadius(AndroidUtilities.dp(12));
            imageView.getImageReceiver().setAutoRepeat(1);
            imageView.getImageReceiver().setAutoRepeatCount(1);
            content.addView(imageView, LayoutHelper.createLinear(78, 78, Gravity.CENTER_HORIZONTAL, 0, 28, 0, 0));
            MediaDataController.getInstance(fragment.getCurrentAccount()).setPlaceholderImageByIndex(imageView, validationResult.plugin.getPack(), validationResult.plugin.getIndex(), "150_150");
        } else {
            ImageView imageView = new ImageView(activity);
            imageView.setScaleType(ImageView.ScaleType.CENTER);
            imageView.setImageResource(R.drawable.plugins_filled);
            imageView.setColorFilter(Theme.getColor(Theme.key_featuredStickers_buttonText, resourcesProvider));
            imageView.setBackground(Theme.createCircleDrawable(AndroidUtilities.dp(78), Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider)));
            content.addView(imageView, LayoutHelper.createLinear(78, 78, Gravity.CENTER_HORIZONTAL, 0, 28, 0, 0));
        }

        titleView = new TextView(activity);
        titleView.setGravity(Gravity.CENTER_HORIZONTAL);
        titleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        titleView.setTextSize(1, 18);
        titleView.setTypeface(AndroidUtilities.bold());
        titleView.setText(validationResult.plugin.getName());
        content.addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 40, 16, 40, 0));

        TextViewEffects subtitleView = new TextViewEffects(activity, resourcesProvider);
        subtitleView.setGravity(Gravity.CENTER_HORIZONTAL);
        subtitleView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
        subtitleView.setLinkTextColor(Theme.getColor(Theme.key_dialogTextLink, resourcesProvider));
        subtitleView.setTypeface(AndroidUtilities.regular());
        subtitleView.setTextSize(1, 14);
        SpannableStringBuilder subtitle = new SpannableStringBuilder(LocaleController.getString(R.string.PluginVersion)).append(" ");
        int strikeStart = subtitle.length();
        if (updating && existingPlugin != null) {
            subtitle.append(existingPlugin.getVersion()).append(" → ").append(validationResult.plugin.getVersion());
            subtitle.setSpan(new StrikethroughSpan(), strikeStart, strikeStart + existingPlugin.getVersion().length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else {
            subtitle.append(validationResult.plugin.getVersion());
        }
        subtitle.append(" • ").append(LocaleUtils.formatWithUsernames(validationResult.plugin.getAuthor(), fragment, new Runnable() {
            @Override
            public void run() {
                dismiss();
            }
        }));
        subtitleView.setText(subtitle);
        content.addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 21, 4, 21, 0));

        final LinearLayout sourceBadge = new LinearLayout(activity);
        sourceBadge.setOrientation(LinearLayout.HORIZONTAL);
        sourceBadge.setGravity(Gravity.CENTER);
        // Recognition is provenance, never a safety verdict or a green security seal.
        final int sourceColor = Theme.getColor(params.trusted ? Theme.key_windowBackgroundWhiteBlueText : Theme.key_windowBackgroundWhiteGrayText, resourcesProvider);
        sourceBadge.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(20), AndroidUtilities.multiplyAlphaComponent(sourceColor, 26f / 255f)));
        sourceBadge.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(6), AndroidUtilities.dp(16), AndroidUtilities.dp(6));
        ScaleStateListAnimator.apply(sourceBadge, 0.05f, 1.5f);
        ImageView sourceIcon = new ImageView(activity);
        sourceIcon.setImageResource(params.trusted ? R.drawable.msg2_policy : R.drawable.filled_unknown);
        sourceIcon.setColorFilter(sourceColor);
        sourceBadge.addView(sourceIcon, LayoutHelper.createLinear(14, 14, Gravity.CENTER_VERTICAL, 0, 0, 6, 0));
        TextView sourceText = new TextView(activity);
        sourceText.setTextColor(sourceColor);
        sourceText.setTypeface(AndroidUtilities.regular());
        sourceText.setTextSize(1, 13);
        sourceText.setText(PluginStrings.get(params.trusted ? R.string.HihigramPluginSourceRecognized : R.string.HihigramPluginSourceUnknown));
        sourceBadge.addView(sourceText, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
        sourceBadge.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSourceHint(sourceBadge, params);
            }
        });
        content.addView(sourceBadge, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 12, 0, 0));

        LinearLayout reviewChips = new LinearLayout(activity);
        reviewChips.setOrientation(LinearLayout.HORIZONTAL);
        reviewChips.setGravity(Gravity.CENTER);
        TextView viewSourceChip = createReviewChip(activity, PluginStrings.get(R.string.HihigramPluginViewSource));
        viewSourceChip.setOnClickListener(v -> openFile(params));
        reviewChips.addView(viewSourceChip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 0, 8, 0, 0));
        TextView aiReviewChip = createReviewChip(activity, PluginStrings.get(R.string.HihigramPluginAiReview));
        aiReviewChip.setOnClickListener(v -> startAiReview(params.filePath));
        reviewChips.addView(aiReviewChip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        content.addView(reviewChips, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 8, 0, 0));
        rows.add(root);

        descriptionView = new TextViewEffects(activity, resourcesProvider);
        descriptionView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        descriptionView.setLinkTextColor(Theme.getColor(Theme.key_dialogTextLink, resourcesProvider));
        descriptionView.setTypeface(AndroidUtilities.regular());
        descriptionView.setTextSize(1, 15);
        descriptionView.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(14), AndroidUtilities.dp(16), AndroidUtilities.dp(12));
        descriptionView.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(16), getThemedColor(Theme.key_windowBackgroundWhite)));
        if (!TextUtils.isEmpty(originalDescription)) {
            FrameLayout descriptionRow = new FrameLayout(activity);
            descriptionRow.addView(descriptionView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 8, 20, 8, 0));
            rows.add(descriptionRow);
            showDescription(originalDescription);
        }

        if (validationResult.plugin.getRequirements() != null && !validationResult.plugin.getRequirements().isEmpty()) {
            PluginRequirementsView requirementsView = new PluginRequirementsView(activity, resourcesProvider);
            requirementsView.setRequirements(validationResult.plugin.getRequirements());
            FrameLayout requirementsRow = new FrameLayout(activity);
            requirementsRow.addView(requirementsView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 16, 12, 16, 0));
            rows.add(requirementsRow);
        }

        final List<String> offeredPermissions = offeredPermissions(validationResult.plugin);
        if (!offeredPermissions.isEmpty()) {
            LinearLayout permissionsContainer = new LinearLayout(activity);
            permissionsContainer.setOrientation(LinearLayout.VERTICAL);
            permissionsContainer.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(10), AndroidUtilities.dp(16), AndroidUtilities.dp(2));

            TextView header = new TextView(activity);
            header.setText(LocaleController.getString(R.string.PluginPermissionsTitle));
            header.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
            header.setTypeface(AndroidUtilities.bold());
            header.setTextSize(1, 15);
            permissionsContainer.addView(header, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 6));

            List<String> preselected = app.exteraless.plugins.PluginPermissions.getStored(validationResult.plugin.getId());
            for (String perm : offeredPermissions) {
                LinearLayout permissionRow = new LinearLayout(activity);
                permissionRow.setOrientation(LinearLayout.HORIZONTAL);
                permissionRow.setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6));

                CheckBox2 checkBox = new CheckBox2(activity, 21, resourcesProvider);
                checkBox.setColor(Theme.key_radioBackgroundChecked, Theme.key_checkboxDisabled, Theme.key_checkboxCheck);
                checkBox.setDrawUnchecked(true);
                checkBox.setChecked(preselected != null && preselected.contains(perm), false);
                permissionChecks.put(perm, checkBox);
                permissionRow.addView(checkBox, LayoutHelper.createLinear(24, 24, Gravity.TOP, 0, 1, 8, 0));

                TextView permissionText = new TextView(activity);
                permissionText.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
                permissionText.setTextSize(1, 14);
                CharSequence permTitle = app.exteraless.plugins.ui.PluginPermissionsActivity.titleOf(perm);
                CharSequence permInfo = app.exteraless.plugins.ui.PluginPermissionsActivity.infoOf(perm);
                permissionText.setText(TextUtils.isEmpty(permInfo) ? permTitle : permTitle + "\n" + permInfo);
                permissionRow.addView(permissionText, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));
                permissionRow.setOnClickListener(v -> checkBox.setChecked(!checkBox.isChecked(), true));
                permissionsContainer.addView(permissionRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            }
            rows.add(permissionsContainer);
        }

        Map<String, List<String>> storedScan = app.exteraless.plugins.PluginCapabilityScan.load(validationResult.plugin.getId());
        // Only real risk indicators deserve a red warning; an undeclared permission list is not one.
        if (app.exteraless.plugins.PluginCapabilityScan.isObfuscated(storedScan)) {
            TextView warning = new TextView(activity);
            warning.setTextColor(Theme.getColor(Theme.key_text_RedRegular, resourcesProvider));
            warning.setTypeface(AndroidUtilities.regular());
            warning.setTextSize(1, 13);
            warning.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(4), AndroidUtilities.dp(20), AndroidUtilities.dp(8));
            warning.setText(PluginStrings.get(R.string.HihigramPluginConfirmInfo));
            rows.add(warning);
        }
        if (app.exteraless.plugins.PluginCapabilityScan.isObfuscated(storedScan)) {
            TextView obfuscatedInfo = new TextView(activity);
            obfuscatedInfo.setTextColor(Theme.getColor(Theme.key_text_RedRegular, resourcesProvider));
            obfuscatedInfo.setTextSize(1, 13);
            obfuscatedInfo.setPadding(AndroidUtilities.dp(20), 0, AndroidUtilities.dp(20), AndroidUtilities.dp(6));
            obfuscatedInfo.setText(PluginStrings.get(R.string.HihigramPluginObfuscatedInfo));
            rows.add(obfuscatedInfo);
        }

        app.exteraless.plugins.PluginCapabilityScan.DexInfo dexInfo = app.exteraless.plugins.PluginCapabilityScan.dexInfo(storedScan);
        if (dexInfo != null) {
            String size = AndroidUtilities.formatFileSize(dexInfo.size);
            TextView dexCard = new TextView(activity);
            dexCard.setTextSize(1, 13);
            dexCard.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(4), AndroidUtilities.dp(20), AndroidUtilities.dp(8));
            dexCard.setTextColor(dexInfo.loaded
                    ? Theme.getColor(Theme.key_text_RedRegular, resourcesProvider)
                    : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
            String summary = String.format(PluginStrings.get(dexInfo.loaded
                    ? R.string.HihigramPluginDexLoaded : R.string.HihigramPluginDexUnused), size);
            if (!dexInfo.classes.isEmpty()) {
                summary += "\n" + String.format(PluginStrings.get(R.string.HihigramPluginDexClasses),
                        TextUtils.join(", ", dexInfo.classes.subList(0, Math.min(6, dexInfo.classes.size()))));
            }
            dexCard.setText(summary);
            rows.add(dexCard);
        }

        analysisSection = new PluginAnalysisSection(activity, resourcesProvider);
        FrameLayout analysisRow = new FrameLayout(activity);
        analysisRow.addView(analysisSection, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 8, 16, 8, 4));
        rows.add(analysisRow);

        TextView stateInfo = new TextView(activity);
        stateInfo.setText(PluginStrings.get(updating ? R.string.HihigramPluginUpdateStateInfo
                : ExteraConfig.pluginsSafeMode ? R.string.HihigramPluginInstallSafeModeInfo
                : R.string.HihigramPluginInstallDisabledInfo));
        stateInfo.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
        stateInfo.setTypeface(AndroidUtilities.regular());
        stateInfo.setTextSize(1, 13);
        stateInfo.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(8), AndroidUtilities.dp(20), AndroidUtilities.dp(8));
        rows.add(stateInfo);

        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.VERTICAL);
        ThemeBind.backgroundColor(footer, Theme.key_windowBackgroundGray, resourcesProvider);
        ButtonWithCounterView installButton = new ButtonWithCounterView(activity, true, resourcesProvider);
        installButton.setRound();
        setDelegate(new BottomSheetDelegate() {
            @Override
            public boolean canDismiss() {
                return !installButton.isLoading();
            }
        });
        installButton.setText(LocaleController.getString(updating ? R.string.UpdatePlugin : R.string.InstallPlugin), false);
        installButton.setEnabled(false);
        installButton.setAlpha(0.5f);
        installButton.setSubText(PluginStrings.get(R.string.HihigramPluginAnalysisLoading), false);
        installButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (installButton.isLoading() || installing || !analysisReady || analysisResult == null || !analysisIntegrityMatches) {
                    return;
                }
                PluginsController.PluginsEngine engine = PluginsController.engines.get(PluginsConstants.PYTHON);
                if (!(engine instanceof PythonPluginsEngine)) {
                    return;
                }
                if (!analysisAcknowledged && hasRiskIndicators(storedScan, analysisResult)) {
                    new AlertDialog.Builder(activity, resourcesProvider)
                            .setTitle(PluginStrings.get(R.string.HihigramPluginConfirmTitle))
                            .setMessage(PluginStrings.get(R.string.HihigramPluginConfirmInfo))
                            .setPositiveButton(LocaleController.getString(R.string.Continue), (dialog, which) -> {
                                analysisAcknowledged = true;
                                installButton.performClick();
                            })
                            .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                            .show();
                    return;
                }
                final PluginAnalyzer.Result analyzed = analysisResult;
                final boolean enableOnSuccess = enableAfterInstallation && !ExteraConfig.pluginsSafeMode;
                installing = true;
                final AtomicBoolean cancelled = new AtomicBoolean(false);
                installationCancelled = cancelled;
                final AlertDialog progressDialog = new AlertDialog.Builder(activity, resourcesProvider)
                        .setTitle(LocaleController.getString(updating ? R.string.UpdatePlugin : R.string.InstallPlugin))
                        .setMessage(LocaleController.getString(R.string.PluginDependencyPreparing))
                        .setNegativeButton(LocaleController.getString(R.string.Cancel), (dialog, which) -> cancelled.set(true))
                        .setOnCancelListener(dialog -> cancelled.set(true))
                        .create();
                installationProgressDialog = progressDialog;
                progressDialog.setCanceledOnTouchOutside(false);
                installButton.setLoading(true);
                installButton.setSubText(LocaleController.getString(R.string.PluginDependencyPreparing), false);
                setAllowNestedScroll(false);
                setCanDismissWithTouchOutside(false);
                progressDialog.show();
                final com.exteragram.messenger.plugins.pip.PipController.InstallerDelegate dependencyDelegate = new com.exteragram.messenger.plugins.pip.PipController.InstallerDelegate() {
                    @Override
                    public boolean isCancelled() {
                        return cancelled.get();
                    }

                    @Override
                    public void onProgress(String text) {
                        AndroidUtilities.runOnUIThread(() -> {
                            if (!isDismissed() && !cancelled.get() && !TextUtils.isEmpty(text)) {
                                installButton.setSubText(text, false);
                                progressDialog.setMessage(text);
                            }
                        });
                    }
                };
                final String consentedPluginId = validationResult.plugin.getId();
                final boolean hadGrantRecord = app.exteraless.plugins.PluginPermissions.hasRecord(consentedPluginId);
                final List<String> oldGrants = app.exteraless.plugins.PluginPermissions.getStored(consentedPluginId);
                final int oldLevel = app.exteraless.plugins.PluginTrustLevel.getLevel(consentedPluginId);
                final List<String> grantedPermissions = new ArrayList<>();
                for (Map.Entry<String, CheckBox2> entry : permissionChecks.entrySet()) {
                    if (entry.getValue().isChecked()) {
                        grantedPermissions.add(entry.getKey());
                    }
                }
                // Pressing Install is the consent: record it before the plugin runs.
                app.exteraless.plugins.PluginPermissions.setGranted(consentedPluginId, grantedPermissions);
                int newLevel = grantedPermissions.isEmpty()
                        ? app.exteraless.plugins.PluginTrustLevel.ISOLATED
                        : grantedPermissions.contains(app.exteraless.plugins.PluginPermissions.HOOKS)
                        || grantedPermissions.contains(app.exteraless.plugins.PluginPermissions.NATIVE)
                        ? app.exteraless.plugins.PluginTrustLevel.TRUSTED
                        : app.exteraless.plugins.PluginTrustLevel.GATED;
                app.exteraless.plugins.PluginTrustLevel.setLevel(consentedPluginId, newLevel);
                final Utilities.Callback<String> completed = new Utilities.Callback<String>() {
                    @Override
                    public void run(final String error) {
                        if (error != null) {
                            // Failed/cancelled install: put the previous consent back.
                            app.exteraless.plugins.PluginTrustLevel.setLevel(consentedPluginId, oldLevel);
                            if (hadGrantRecord && oldGrants != null) {
                                app.exteraless.plugins.PluginPermissions.setGranted(consentedPluginId, oldGrants);
                            } else if (!hadGrantRecord) {
                                app.exteraless.plugins.PluginPermissions.clear(consentedPluginId);
                            }
                        }
                        AndroidUtilities.runOnUIThread(new Runnable() {
                            @Override
                            public void run() {
                                installing = false;
                                installationCancelled = null;
                                installationProgressDialog = null;
                                if (progressDialog.isShowing()) {
                                    progressDialog.dismiss();
                                }
                                if (isDismissed()) {
                                    releaseSnapshot();
                                    return;
                                }
                                installButton.setLoading(false);
                                installButton.setSubText(null, true);
                                setAllowNestedScroll(true);
                                setCanDismissWithTouchOutside(true);
                                if (error == null) {
                                    if (params.archiveDir != null) {
                                        PluginsController.runOnPluginsQueue(() ->
                                                com.exteragram.messenger.plugins.utils.PluginArchiveHelper.deleteRecursive(
                                                        new File(params.archiveDir)));
                                    }
                                    dismiss();
                                    // Explicit activation is part of the hash-checked engine transaction.
                                    // Do not re-enable later on a separate queue turn using unchecked bytes.
                                    showSuccessBulletin(fragment, validationResult.plugin, updating);
                                } else if (!PythonPluginsEngine.INSTALL_CANCELLED.equals(error)) {
                                    BulletinFactory.of(topBulletinContainer, resourcesProvider)
                                            .createSimpleBulletin(
                                                    R.raw.error,
                                                    LocaleController.formatString(R.string.PluginInstallError, validationResult.plugin.getName()),
                                                    LocaleUtils.createCopySpan(fragment),
                                                    new Runnable() {
                                                        @Override
                                                        public void run() {
                                                            if (AndroidUtilities.addToClipboard(error)) {
                                                                BulletinFactory.of(fragment).createCopyBulletin(LocaleController.getString(R.string.TextCopied)).show();
                                                            }
                                                                }
                                                    })
                                            .show();
                                }
                            }
                        });
                    }
                };
                // Hashing/copying never blocks the UI. Staging verifies the hash once more
                // before metadata parsing, dependency installation, or plugin activation.
                PluginsController.runOnPluginsQueue(() -> {
                    File copy = cancelled.get() ? null : PluginAnalyzer.INSTANCE.installCopy(
                            analyzed.getSnapshot(), params.filePath, analyzed.getSha256());
                    if (copy == null) {
                        AndroidUtilities.runOnUIThread(() -> {
                            if (!isDismissed() && !cancelled.get()) {
                                analysisReady = false;
                                analysisIntegrityMatches = false;
                                installButton.setEnabled(false);
                                installButton.setAlpha(0.5f);
                                analysisSection.showResult(analyzed, false,
                                        () -> startAnalysis(params, validationResult.plugin, installButton));
                                adapter.update(false);
                            }
                        });
                        completed.run(cancelled.get() ? PythonPluginsEngine.INSTALL_CANCELLED
                                : PluginStrings.get(R.string.HihigramPluginIntegrityMismatch));
                        return;
                    }
                    if (params.archiveDir != null) {
                        ((PythonPluginsEngine) engine).loadPluginFromArchive(params.archiveDir, params.archiveSha256,
                                validationResult.plugin, dependencyDelegate, enableOnSuccess, error -> {
                                    if (!copy.equals(analyzed.getSnapshot())) {
                                        PluginsController.runOnPluginsQueue(copy::delete);
                                    }
                                    completed.run(error);
                                });
                    } else {
                        ((PythonPluginsEngine) engine).loadPluginFromFile(copy.getAbsolutePath(), validationResult.plugin,
                                dependencyDelegate, enableOnSuccess, analyzed.getSha256(), error -> {
                                    if (!copy.equals(analyzed.getSnapshot())) {
                                        PluginsController.runOnPluginsQueue(copy::delete);
                                    }
                                    completed.run(error);
                                });
                    }
                });
            }
        });
        footer.addView(installButton, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0, 12, 12, 12, 12));

        // A new install always starts unchecked, even if an old preference survives.
        // Existing enabled updates preserve their choice without showing a false opt-out.
        boolean alreadyEnabled = updating && PluginsController.getInstance().preferences.getBoolean(
                PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + validationResult.plugin.getId(), existingPlugin.isEnabled());
        if (!alreadyEnabled && !ExteraConfig.pluginsSafeMode) {
            final CheckBox2 checkBox = new CheckBox2(activity, 21, resourcesProvider);
            checkBox.setColor(Theme.key_radioBackgroundChecked, Theme.key_checkboxDisabled, Theme.key_checkboxCheck);
            checkBox.setDrawUnchecked(true);
            checkBox.setChecked(enableAfterInstallation, false);
            checkBox.setDrawBackgroundAsArc(10);
            TextView textView = new TextView(activity);
            textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
            textView.setTextSize(1, 14);
            textView.setText(PluginStrings.get(R.string.HihigramPluginEnableAfterInstallation));
            FrameLayout checkWrap = new FrameLayout(activity);
            checkWrap.addView(checkBox, LayoutHelper.createFrame(21, 21, Gravity.CENTER));
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(6), AndroidUtilities.dp(10), AndroidUtilities.dp(6));
            row.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, resourcesProvider), 1, AndroidUtilities.dp(8)));
            ScaleStateListAnimator.apply(row, 0.05f, 1.2f);
            row.addView(checkWrap, LayoutHelper.createLinear(24, 24, Gravity.CENTER_VERTICAL, 0, 0, 6, 0));
            row.addView(textView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
            row.setFocusable(true);
            row.setContentDescription(PluginStrings.get(R.string.HihigramPluginEnableAfterInstallation));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (installing) {
                        return;
                    }
                    checkBox.setChecked(!checkBox.isChecked(), true);
                    enableAfterInstallation = checkBox.isChecked();
                }
            });
            footer.addView(row, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL, 0, 0, 0, 8));
        }
        footer.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int height = bottom - top;
            int previousHeight = recyclerListView.getPaddingBottom();
            if (previousHeight != height) {
                recyclerListView.setPadding(backgroundPaddingLeft, 0, backgroundPaddingLeft, height);
                if (previousHeight == 0 && height > 0) {
                    layoutManager.scrollToPositionWithOffset(0, 0, false);
                }
            }
        });
        containerView.addView(footer, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM, 6, 0, 6, 0));

        headerActions = new LinearLayout(activity);
        headerActions.setOrientation(LinearLayout.HORIZONTAL);
        headerActions.setPadding(AndroidUtilities.dp(2), AndroidUtilities.dp(2), AndroidUtilities.dp(2), AndroidUtilities.dp(2));
        headerActions.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(22), getThemedColor(Theme.key_windowBackgroundWhite)));

        translateButton = new PluginTranslateButton(activity, resourcesProvider);
        translateButton.setTranslation(translation);
        styleHeaderButton(translateButton);
        translateButton.setOnClickListener(v -> toggleTranslation());
        translateButton.setFocusable(true);
        headerActions.addView(translateButton, LayoutHelper.createLinear(40, 40));

        ImageView openButton = new ImageView(activity);
        openButton.setScaleType(ImageView.ScaleType.CENTER);
        openButton.setImageDrawable(ContextCompat.getDrawable(activity, R.drawable.msg_openin));
        openButton.setColorFilter(getThemedColor(Theme.key_windowBackgroundWhiteGrayIcon));
        CharSequence openLabel = LocaleController.getString(R.string.OpenInExternalApp);
        openButton.setContentDescription(openLabel);
        styleHeaderButton(openButton);
        openButton.setOnClickListener(v -> openFile(params));
        headerActions.addView(openButton, LayoutHelper.createLinear(40, 40));
        root.addView(headerActions, LayoutHelper.createFrameRelatively(LayoutHelper.WRAP_CONTENT, 44, Gravity.END | Gravity.TOP, 0, 14, 12, 0));

        expandedTranslateButton = new PluginTranslateButton(activity, resourcesProvider);
        expandedTranslateButton.setTranslation(translation);
        expandedTranslateItem = actionBar.createMenu().addItem(TRANSLATE, 0, resourcesProvider);
        expandedTranslateItem.addView(expandedTranslateButton, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        actionBar.createMenu().addItem(OPEN_FILE, R.drawable.msg_openin, resourcesProvider).setContentDescription(openLabel);
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    dismiss();
                } else if (id == OPEN_FILE) {
                    openFile(params);
                } else if (id == TRANSLATE) {
                    toggleTranslation();
                }
            }
        });
        translation.addListener(translationListener);
        translation.check(translatableTexts);
        updateTranslationActions();
        adapter.update(false);
        layoutManager.scrollToPositionWithOffset(0, 0);

        startAnalysis(params, validationResult.plugin, installButton);

        if (ExteraConfig.preferences != null && !ExteraConfig.preferences.getBoolean(params.trusted ? "recognized_source_hint_v2" : "unknown_source_hint_v2", false)) {
            AndroidUtilities.runOnUIThread(new Runnable() {
                @Override
                public void run() {
                    if (!isDismissed() && sourceBadge.isAttachedToWindow() && sourceBadge.isShown()) {
                        sourceBadge.performClick();
                        ExteraConfig.editor.putBoolean(params.trusted ? "recognized_source_hint_v2" : "unknown_source_hint_v2", true).apply();
                    }
                }
            }, 600L);
        }
    }

    private void startAnalysis(PluginInstallParams params, Plugin plugin, ButtonWithCounterView installButton) {
        if (installing || isDismissed()) {
            return;
        }
        final int generation = ++analysisGeneration;
        if (analysisTask != null) {
            analysisTask.cancel();
            analysisTask = null;
        }
        releaseSnapshot();
        analysisReady = false;
        analysisAcknowledged = false;
        analysisIntegrityMatches = false;
        installButton.setEnabled(false);
        installButton.setAlpha(0.5f);
        installButton.setSubText(PluginStrings.get(R.string.HihigramPluginAnalysisLoading), false);
        analysisSection.showLoading();
        adapter.update(false);
        String previousPath = PluginsController.getInstance().getPluginPath(plugin.getId());
        analysisTask = PluginAnalyzer.INSTANCE.analyze(new PluginAnalyzer.Request(
                params.filePath, new File(params.filePath).getName(), previousPath, false), result -> {
            if (isDismissed() || generation != analysisGeneration) {
                deleteSnapshot(result);
                return kotlin.Unit.INSTANCE;
            }
            analysisTask = null;
            // Parse the analyzed bytes off the UI thread, without importing plugin source.
            // Metadata read before snapshotting must not describe a different candidate.
            PluginsController.runOnPluginsQueue(() -> {
                boolean metadataMatches = false;
                PluginsController.PluginsEngine engine = PluginsController.engines.get(PluginsConstants.PYTHON);
                if (engine instanceof PythonPluginsEngine && result.getSnapshot() != null) {
                    PythonPluginsEngine pythonEngine = (PythonPluginsEngine) engine;
                    PluginsController.PluginValidationResult parsed;
                    if (params.archiveDir != null) {
                        File archiveDir = new File(params.archiveDir);
                        parsed = pythonEngine.validatePluginFromDirectory(archiveDir,
                                com.exteragram.messenger.plugins.utils.PluginArchiveHelper.findMain(archiveDir));
                    } else {
                        parsed = pythonEngine.validatePluginFromFile(result.getSnapshot().getAbsolutePath());
                    }
                    metadataMatches = parsed != null && parsed.error == null
                            && PythonPluginsEngine.matchesInstallMetadata(plugin, parsed.plugin)
                            && (params.expectedPluginId == null || TextUtils.equals(params.expectedPluginId, parsed.plugin.getId()))
                            && (params.expectedVersion == null || TextUtils.equals(params.expectedVersion, parsed.plugin.getVersion()));
                }
                final boolean matches = metadataMatches;
                AndroidUtilities.runOnUIThread(() -> {
                    if (isDismissed() || generation != analysisGeneration) {
                        deleteSnapshot(result);
                        return;
                    }
                    analysisResult = result;
                    analysisIntegrityMatches = result.getSha256() != null && result.getSnapshot() != null
                            && (params.expectedSha256 == null || params.expectedSha256.equalsIgnoreCase(result.getSha256()));
                    analysisReady = analysisIntegrityMatches && matches;
                    installButton.setEnabled(analysisReady);
                    installButton.setAlpha(analysisReady ? 1f : 0.5f);
                    installButton.setSubText(analysisReady ? null : PluginStrings.get(analysisIntegrityMatches
                            ? R.string.HihigramPluginMetadataMismatch : R.string.HihigramPluginIntegrityMismatch), false);
                    analysisSection.showResult(result, analysisIntegrityMatches, matches,
                            () -> startAnalysis(params, plugin, installButton));
                    adapter.update(false);
                });
            });
            return kotlin.Unit.INSTANCE;
        });
    }

    /**
     * Only plugins with concrete risk signals (obfuscation or high-severity analyzer findings)
     * get the scary confirmation. An unavailable/limited/local analysis is not a risk signal.
     */
    private boolean hasRiskIndicators(Map<String, List<String>> scan, PluginAnalyzer.Result result) {
        if (app.exteraless.plugins.PluginCapabilityScan.isObfuscated(scan)) {
            return true;
        }
        if (result == null || result.getReport() == null) {
            return false;
        }
        if (result.getReport().getMaxSeverity() >= 2) {
            return true;
        }
        for (com.exteragram.messenger.plugins.analyzer.AnalyzerReport.Statement statement : result.getReport().getStatements()) {
            if (statement.getSeverity() >= 2) {
                return true;
            }
        }
        return false;
    }

    private List<String> offeredPermissions(Plugin plugin) {
        java.util.LinkedHashSet<String> result = new java.util.LinkedHashSet<>();
        if (plugin != null && plugin.permissionsDeclared) {
            result.addAll(plugin.permissions);
        }
        if (plugin != null) {
            List<String> stored = app.exteraless.plugins.PluginPermissions.getStored(plugin.getId());
            if (stored != null) {
                result.addAll(stored);
            }
        }
        if (result.isEmpty()) {
            // Nothing declared: show everything the model can grant rather than pretending
            // the plugin needs nothing.
            result.addAll(app.exteraless.plugins.PluginPermissions.REQUESTABLE);
        }
        result.remove(app.exteraless.plugins.PluginPermissions.UI);
        return app.exteraless.plugins.PluginPermissions.sanitize(result);
    }

    private void releaseSnapshot() {
        deleteSnapshot(analysisResult);
        analysisResult = null;
    }

    private static void deleteSnapshot(PluginAnalyzer.Result result) {
        if (result != null && result.getSnapshot() != null) {
            PluginsController.runOnPluginsQueue(() -> result.getSnapshot().delete());
        }
    }

    @Override
    protected CharSequence getTitle() {
        return translation == null ? "" : translation.text(originalTitle);
    }

    @Override
    protected RecyclerListView.SelectionAdapter createAdapter(RecyclerListView listView) {
        BaseFragment fragment = getBaseFragment();
        adapter = new UniversalAdapter(listView, getContext(), fragment.getCurrentAccount(), fragment.getClassGuid(), true,
                (items, unused) -> {
                    if (rows != null) {
                        for (View row : rows) {
                            items.add(UItem.asCustom(row, LayoutHelper.WRAP_CONTENT));
                        }
                    }
                }, resourcesProvider);
        adapter.setApplyBackground(false);
        return adapter;
    }

    @Override
    protected void onPreDraw(Canvas canvas, int top, float progressToFullView) {
        if (headerActions == null) {
            return;
        }
        float alpha = 1f - Utilities.clamp(progressToFullView, 1f, 0f);
        headerActions.setAlpha(alpha);
        int visibility = alpha > 0f ? View.VISIBLE : View.INVISIBLE;
        if (headerActions.getVisibility() != visibility) {
            headerActions.setVisibility(visibility);
        }
        boolean headerActive = alpha > 0.5f;
        int accessibility = headerActive ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS;
        if (headerActions.getImportantForAccessibility() != accessibility) {
            headerActions.setImportantForAccessibility(accessibility);
            for (int i = 0; i < headerActions.getChildCount(); i++) {
                View button = headerActions.getChildAt(i);
                button.setEnabled(headerActive);
                button.setClickable(headerActive);
            }
            actionBarIgnoreTouchEvents = headerActive;
            actionBar.setImportantForAccessibility(headerActive ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        }
    }

    private void styleHeaderButton(View button) {
        button.setBackground(Theme.createSelectorDrawable(getThemedColor(Theme.key_dialogButtonSelector), 1, AndroidUtilities.dp(20)));
        ScaleStateListAnimator.apply(button, 0.15f, 1.5f);
    }

    private TextView createReviewChip(Activity activity, String text) {
        TextView chip = new TextView(activity);
        chip.setText(text);
        chip.setTextSize(1, 13);
        chip.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, resourcesProvider));
        chip.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(14),
                Theme.getColor(Theme.key_windowBackgroundGray, resourcesProvider)));
        chip.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(6), AndroidUtilities.dp(12), AndroidUtilities.dp(6));
        ScaleStateListAnimator.apply(chip, 0.05f, 1.5f);
        return chip;
    }

    /** Sends a bounded source excerpt to the configured AI service for a quick review. */
    private void startAiReview(String filePath) {
        if (!AiController.canUseAI()) {
            BulletinFactory.of(topBulletinContainer, resourcesProvider)
                    .createSimpleBulletin(R.raw.error, PluginStrings.get(R.string.HihigramPluginAiReviewUnavailable)).show();
            return;
        }
        final File file = new File(filePath);
        if (!file.isFile()) {
            return;
        }
        final StringBuilder source = new StringBuilder();
        try (java.io.InputStream in = new java.io.FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while (source.length() < 120000 && (read = in.read(buffer)) != -1) {
                source.append(new String(buffer, 0, read, java.nio.charset.StandardCharsets.UTF_8));
            }
        } catch (Throwable t) {
            FileLog.e("AI review: cannot read plugin source", t);
        }
        String prompt = PluginStrings.get(R.string.HihigramPluginAiReviewPrompt) + "\n\n" + source;
        new Client.Builder().account(getBaseFragment().getCurrentAccount()).build().getResponse(prompt, new GenerationCallback() {
            @Override
            public void onResponse(String response) {
                AndroidUtilities.runOnUIThread(() -> {
                    if (!isDismissed() && getBaseFragment().getParentActivity() != null) {
                        new AlertDialog.Builder(getBaseFragment().getParentActivity(), resourcesProvider)
                                .setTitle(PluginStrings.get(R.string.HihigramPluginAiReview))
                                .setMessage(response)
                                .setPositiveButton(LocaleController.getString(R.string.OK), null)
                                .show();
                    }
                });
            }

            @Override
            public void onChunk(String chunk) {
            }

            @Override
            public void onError(int code, String message) {
                AndroidUtilities.runOnUIThread(() -> BulletinFactory.of(topBulletinContainer, resourcesProvider)
                        .createSimpleBulletin(R.raw.error, PluginStrings.get(R.string.HihigramPluginAiReviewFailed)).show());
            }
        });
    }

    private void openFile(PluginInstallParams params) {
        File file = new File(params.filePath);
        if (file.exists() && PluginFileViewer.getInstance().open(getBaseFragment(), file, file.getName())) {
            dismiss();
        }
    }

    private void toggleTranslation() {
        if (translation.isLoading() || translatableTexts.isEmpty()) {
            return;
        }
        if (translation.getEnabled()) {
            translation.setEnabled(false);
        } else {
            startingTranslation = true;
            try {
                translation.setEnabled(true);
                translation.check(translatableTexts);
            } finally {
                startingTranslation = false;
            }
            onTranslationChanged(false);
        }
    }

    private void onTranslationChanged(boolean failed) {
        if (isDismissed() || startingTranslation) {
            return;
        }
        if (failed) {
            translation.setEnabled(false);
            BulletinFactory.of(topBulletinContainer, resourcesProvider)
                    .createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.TranslationFailedAlert1)).show();
        }
        if (!translation.isLoading()) {
            String title = translation.text(originalTitle);
            if (!TextUtils.equals(titleView.getText(), title)) {
                titleView.setText(title);
                updateTitleAnimated();
            }
            if (!TextUtils.isEmpty(originalDescription)) {
                showDescription(translation.text(originalDescription));
            }
        }
        updateTranslationActions();
    }

    private void showDescription(String text) {
        if (!TextUtils.equals(displayedDescription, text)) {
            displayedDescription = text;
            descriptionView.setText(LocaleUtils.fullyFormatText(text, getBaseFragment(), this::dismiss));
        }
    }

    private void updateTranslationActions() {
        translateButton.updateState();
        expandedTranslateButton.updateState();
        boolean visible = !translatableTexts.isEmpty() && translateButton.isEntryVisible();
        translateButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        expandedTranslateItem.setVisibility(visible ? View.VISIBLE : View.GONE);
        CharSequence label = LocaleController.getString(translateButton.isLoading() ? R.string.Loading
                : translateButton.isResetState() ? R.string.PluginsSettingsShowOriginal : R.string.TranslateMessage);
        translateButton.setContentDescription(label);
        expandedTranslateItem.setContentDescription(label);
    }

    private void showSourceHint(final View anchor, PluginInstallParams params) {
        if (container == null || getContext() == null) {
            return;
        }
        if (currentHint != null) {
            currentHint.hide();
            currentHint = null;
        }
        String provenance = params.sourceId > 0
                ? PluginStrings.format(R.string.HihigramPluginSourceChannel, params.sourceId,
                        TextUtils.isEmpty(params.sourceRecognizedBy) ? PluginStrings.get(R.string.HihigramPluginSourceNoListing) : params.sourceRecognizedBy)
                : PluginStrings.get(R.string.HihigramPluginSourceNoChannel);
        CharSequence text = provenance + "\n\n" + PluginStrings.get(R.string.HihigramPluginSourceLimits)
                + "\n\n" + PluginStrings.get(params.expectedSha256 != null
                        ? R.string.HihigramPluginSourceIndexIntegrity : R.string.HihigramPluginSourceNoChecksum);
        final HintView2 hintView = new HintView2(getContext(), 3)
                .setMultilineText(true)
                .setBgColor(Theme.getColor(Theme.key_undo_background, resourcesProvider))
                .setTextColor(Theme.getColor(Theme.key_undo_infoColor, resourcesProvider))
                .setText(text)
                .setTextAlign(Layout.Alignment.ALIGN_CENTER)
                .allowBlur(true)
                .setRounding(12.0f)
                .setRoundingWithCornerEffect(false);
        hintView.setMaxWidthPx(HintView2.cutInFancyHalf(text, hintView.getTextPaint()));
        container.addView(hintView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 100, Gravity.TOP | Gravity.FILL_HORIZONTAL, 32, 0, 32, 0));
        currentHint = hintView;
        container.post(new Runnable() {
            @Override
            public void run() {
                int[] anchorPosition = new int[2];
                anchor.getLocationInWindow(anchorPosition);
                int[] containerPosition = new int[2];
                container.getLocationInWindow(containerPosition);
                anchorPosition[0] -= containerPosition[0];
                anchorPosition[1] -= containerPosition[1];
                final float anchorCenterX = anchorPosition[0] + anchor.getMeasuredWidth() / 2.0f;
                final float hintCenterX = hintView.getLeft() + hintView.getMeasuredWidth() / 2.0f;
                hintView.setTranslationY(anchorPosition[1] - hintView.getMeasuredHeight() - AndroidUtilities.dp(6));
                hintView.setJointPx(0.5f, anchorCenterX - hintCenterX);
                hintView.setDuration(5500L);
                hintView.show();
            }
        });
    }

    private void showSuccessBulletin(final BaseFragment fragment, final Plugin plugin, final boolean updating) {
        final BulletinFactory bulletinFactory = BulletinFactory.of(fragment);
        final CharSequence text = LocaleController.formatString(updating ? R.string.PluginUpdated : R.string.PluginInstalled, plugin.getName());
        if (plugin.getPack() == null || plugin.getIndex() < 0) {
            bulletinFactory.createSimpleBulletin(R.raw.contact_check, text).show();
            return;
        }

        final AtomicBoolean shown = new AtomicBoolean(false);
        final Runnable fallback = new Runnable() {
            @Override
            public void run() {
                if (shown.getAndSet(true)) {
                    return;
                }
                bulletinFactory.createSimpleBulletin(R.raw.contact_check, text).show();
            }
        };
        AndroidUtilities.runOnUIThread(fallback, 300L);

        TLRPC.TL_inputStickerSetShortName inputStickerSet = new TLRPC.TL_inputStickerSetShortName();
        inputStickerSet.short_name = plugin.getPack();
        MediaDataController.getInstance(fragment.getCurrentAccount()).getStickerSet(inputStickerSet, 0, false, new Utilities.Callback<TLRPC.TL_messages_stickerSet>() {
            @Override
            public void run(TLRPC.TL_messages_stickerSet set) {
                AndroidUtilities.runOnUIThread(new Runnable() {
                    @Override
                    public void run() {
                        if (shown.get()) {
                            return;
                        }
                        TLRPC.Document document = null;
                        if (set != null && set.documents != null && plugin.getIndex() >= 0 && plugin.getIndex() < set.documents.size()) {
                            document = set.documents.get(plugin.getIndex());
                        }
                        if (document == null || shown.getAndSet(true)) {
                            return;
                        }
                        AndroidUtilities.cancelRunOnUIThread(fallback);
                        bulletinFactory.createSimpleBulletin(document, text).show();
                    }
                });
            }
        });
    }

    @Override
    public void onDismissAnimationStart() {
        ++analysisGeneration;
        if (analysisTask != null) {
            analysisTask.cancel();
            analysisTask = null;
        }
        if (installationCancelled != null) {
            installationCancelled.set(true);
        }
        if (installationProgressDialog != null) {
            installationProgressDialog.dismiss();
            installationProgressDialog = null;
        }
        if (!installing) {
            releaseSnapshot();
        }
        // An active installer owns this snapshot until its completion callback.
        translation.removeListener(translationListener);
        hideSourceHint();
    }

    @Override
    protected void onSwipeStarts() {
        hideSourceHint();
    }

    private void hideSourceHint() {
        if (currentHint != null) {
            currentHint.hide();
            currentHint = null;
        }
    }

    public static class PluginInstallParams {
        public final String filePath;
        /** Unpacked archive directory for .elyx/.eaf installs; null for single-file plugins. */
        public final String archiveDir;
        /** SHA-256 of the unpacked archive tree, verified again before installing. */
        public final String archiveSha256;
        /** Compatibility name: recognized channel provenance, NOT a safety assertion. */
        public final boolean trusted;
        public final long sourceId;
        public final String sourceRecognizedBy;
        public final String expectedSha256;
        public final String expectedPluginId;
        public final String expectedVersion;

        public PluginInstallParams(String filePath, boolean trusted) {
            // A caller-supplied boolean has no verifiable provenance. Keep the signature for
            // existing callers, but do not turn it into a recognized-channel security badge.
            this(filePath, 0, null, null, null, null);
        }

        public PluginInstallParams(String filePath, boolean trusted, String archiveDir, String archiveSha256) {
            this(filePath, 0, null, null, null, null, archiveDir, archiveSha256);
        }

        public PluginInstallParams(String filePath, long sourceId, String sourceRecognizedBy,
                                   String expectedSha256, String expectedPluginId, String expectedVersion) {
            this(filePath, sourceId, sourceRecognizedBy, expectedSha256, expectedPluginId, expectedVersion, null, null);
        }

        public PluginInstallParams(String filePath, long sourceId, String sourceRecognizedBy,
                                   String expectedSha256, String expectedPluginId, String expectedVersion,
                                   String archiveDir, String archiveSha256) {
            this.filePath = filePath;
            this.sourceId = sourceId;
            this.sourceRecognizedBy = sourceRecognizedBy;
            this.trusted = sourceId > 0 && !TextUtils.isEmpty(sourceRecognizedBy);
            this.expectedSha256 = expectedSha256;
            this.expectedPluginId = expectedPluginId;
            this.expectedVersion = expectedVersion;
            this.archiveDir = archiveDir;
            this.archiveSha256 = archiveSha256;
        }

        public boolean isArchive() {
            return archiveDir != null;
        }

        public PluginInstallParams withFilePath(String path) {
            return new PluginInstallParams(path, sourceId, sourceRecognizedBy, expectedSha256, expectedPluginId,
                    expectedVersion, archiveDir, archiveSha256);
        }

        public static PluginInstallParams of(MessageObject messageObject) {
            return messageObject == null ? null : of(messageObject, MessageHelper.getPathToMessage(messageObject));
        }

        public static PluginInstallParams of(MessageObject messageObject, String filePath) {
            if (messageObject == null) {
                return new PluginInstallParams(filePath, false);
            }
            long sourceId = 0;
            if (messageObject.isForwarded()) {
                Long forwardedFromId = messageObject.getForwardedFromId();
                if (forwardedFromId != null && forwardedFromId < 0) {
                    sourceId = -forwardedFromId;
                }
            } else if (messageObject.isFromChannel() && !messageObject.isFromChat() && messageObject.getDialogId() < 0) {
                sourceId = -messageObject.getDialogId();
            }
            String[] parts = tw.nekomimi.nekogram.helpers.remote.TrustedPluginsRemoteHelper.getInstance()
                    .recognitionParts(sourceId, messageObject.currentAccount);
            String recognizedBy = TextUtils.isEmpty(parts[0]) ? null
                    : PluginStrings.format(R.string.HihigramPluginSourceCachedLists, parts[0]);
            if (!TextUtils.isEmpty(parts[1])) {
                String fallback = PluginStrings.format(R.string.HihigramPluginSourceBundledIds, parts[1]);
                recognizedBy = recognizedBy == null ? fallback : recognizedBy + "; " + fallback;
            }
            return new PluginInstallParams(filePath, sourceId, recognizedBy, null, null, null);
        }
    }
}

