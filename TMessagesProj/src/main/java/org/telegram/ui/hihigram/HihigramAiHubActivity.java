package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.TextUtils;
import android.widget.Toast;

import com.exteragram.messenger.ai.AiConfig;
import com.exteragram.messenger.ai.ui.activities.AiPreferencesActivity;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.hihigram.HihigramAiHub;
import org.telegram.ui.ActionBar.AlertDialog;

import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;
import tw.nekomimi.nekogram.llm.net.OpenAICompatClient;
import tw.nekomimi.nekogram.settings.NekoTranslatorSettingsActivity;

/**
 * P0-5 AI Hub: provider format, key rotation, proxy, generation overrides,
 * translation prompt, MCP servers and speech post-processing configuration.
 */
public class HihigramAiHubActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return getString(R.string.HihigramAiHubTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(getString(R.string.HihigramAiHubInfo));

        page.header(getString(R.string.HihigramAiHubProvidersHeader));
        page.action(getString(R.string.HihigramAiHubChatSettingsTitle),
                getString(R.string.HihigramAiHubChatSettingsAbout),
                R.drawable.ai_chat,
                a -> a.presentFragment(new AiPreferencesActivity()));
        page.action(getString(R.string.HihigramAiHubTranslatorSettingsTitle),
                getString(R.string.HihigramAiHubTranslatorSettingsAbout),
                R.drawable.msg_language,
                a -> a.presentFragment(new NekoTranslatorSettingsActivity()));
        page.choice(HihigramFeatureKeys.AI_API_FORMAT,
                getString(R.string.HihigramAiHubApiFormatTitle),
                getString(R.string.HihigramAiHubApiFormatAbout),
                new String[]{
                        getString(R.string.HihigramAiHubApiFormatOpenAiChat),
                        getString(R.string.HihigramAiHubApiFormatOpenAiResponses),
                        getString(R.string.HihigramAiHubApiFormatAnthropic),
                        getString(R.string.HihigramAiHubApiFormatCustom)
                },
                new String[]{
                        HihigramAiHub.FORMAT_OPENAI_CHAT,
                        HihigramAiHub.FORMAT_OPENAI_RESPONSES,
                        HihigramAiHub.FORMAT_ANTHROPIC,
                        HihigramAiHub.FORMAT_CUSTOM
                },
                HihigramAiHub.FORMAT_OPENAI_CHAT);
        page.text(HihigramFeatureKeys.AI_PROXY_URL,
                getString(R.string.HihigramAiHubProxyTitle),
                getString(R.string.HihigramAiHubProxyAbout),
                "");

        page.header(getString(R.string.HihigramAiHubKeysHeader));
        page.toggle(HihigramFeatureKeys.AI_MULTI_KEY_ENABLED,
                getString(R.string.HihigramAiHubMultiKeyTitle),
                getString(R.string.HihigramAiHubMultiKeyAbout),
                false);
        page.choice(HihigramFeatureKeys.AI_KEY_ROTATION_MODE,
                getString(R.string.HihigramAiHubRotationModeTitle),
                getString(R.string.HihigramAiHubRotationModeAbout),
                new String[]{
                        getString(R.string.HihigramAiHubRotationRoundRobin),
                        getString(R.string.HihigramAiHubRotationFailover)
                },
                new String[]{
                        HihigramAiHub.ROTATION_ROUND_ROBIN,
                        HihigramAiHub.ROTATION_FAILOVER
                },
                HihigramAiHub.ROTATION_ROUND_ROBIN);
        page.multiline(HihigramFeatureKeys.AI_EXTRA_KEYS,
                getString(R.string.HihigramAiHubExtraKeysTitle),
                getString(R.string.HihigramAiHubExtraKeysAbout),
                "");

        page.header(getString(R.string.HihigramAiHubGenerationHeader));
        page.toggle(HihigramFeatureKeys.AI_STREAMING,
                getString(R.string.HihigramAiHubStreamingTitle),
                getString(R.string.HihigramAiHubStreamingAbout),
                HihigramAiHub.isStreamingEnabled());
        page.toggle(HihigramFeatureKeys.AI_INSERT_AS_QUOTE,
                getString(R.string.HihigramAiHubInsertQuoteTitle),
                getString(R.string.HihigramAiHubInsertQuoteAbout),
                HihigramAiHub.isInsertAsQuoteEnabled());
        page.toggle(HihigramFeatureKeys.AI_SAVE_HISTORY,
                getString(R.string.HihigramAiHubSaveHistoryTitle),
                getString(R.string.HihigramAiHubSaveHistoryAbout),
                HihigramAiHub.isSaveHistoryEnabled());

        page.header(getString(R.string.HihigramAiHubTranslationHeader));
        page.multiline(HihigramFeatureKeys.AI_TRANSLATION_PROMPT,
                getString(R.string.HihigramAiHubTranslationPromptTitle),
                getString(R.string.HihigramAiHubTranslationPromptAbout),
                "");

        page.header(getString(R.string.HihigramAiHubMcpHeader));
        page.toggle(HihigramFeatureKeys.AI_MCP_ENABLED,
                getString(R.string.HihigramAiHubMcpEnabledTitle),
                getString(R.string.HihigramAiHubMcpEnabledAbout),
                false);
        page.multiline(HihigramFeatureKeys.AI_MCP_SERVERS,
                getString(R.string.HihigramAiHubMcpServersTitle),
                getString(R.string.HihigramAiHubMcpServersAbout),
                "");

        page.header(getString(R.string.HihigramAiHubSttHeader));
        page.toggle(HihigramFeatureKeys.AI_STT_POSTPROCESS,
                getString(R.string.HihigramAiHubSttEnabledTitle),
                getString(R.string.HihigramAiHubSttEnabledAbout),
                false);
        page.multiline(HihigramFeatureKeys.AI_STT_POSTPROCESS_PROMPT,
                getString(R.string.HihigramAiHubSttPromptTitle),
                getString(R.string.HihigramAiHubSttPromptAbout),
                "");

        page.header(getString(R.string.HihigramAiHubUnifiedHeader));
        page.info(getString(R.string.HihigramAiHubUnifiedInfo));
        page.text(HihigramFeatureKeys.AI_PROVIDER,
                getString(R.string.HihigramAiHubUnifiedProvider),
                getString(R.string.HihigramAiHubUnifiedProviderAbout), "");
        page.text(HihigramFeatureKeys.AI_MODEL_NAME,
                getString(R.string.HihigramAiHubUnifiedModel),
                getString(R.string.HihigramAiHubUnifiedModelAbout), "");
        page.multiline(HihigramFeatureKeys.AI_SUMMARY_PROMPT,
                getString(R.string.HihigramAiHubUnifiedSummaryPrompt),
                getString(R.string.HihigramAiHubUnifiedSummaryPromptAbout), "");
        page.toggle(HihigramFeatureKeys.AI_AUTO_SUMMARY,
                getString(R.string.HihigramAiHubUnifiedAutoSummary),
                getString(R.string.HihigramAiHubUnifiedAutoSummaryAbout), false);
        page.text(HihigramFeatureKeys.AI_STT_LANGUAGE,
                getString(R.string.HihigramAiHubUnifiedSttLanguage),
                getString(R.string.HihigramAiHubUnifiedSttLanguageAbout), "");
        page.text(HihigramFeatureKeys.AI_MCP_TOOLS,
                getString(R.string.HihigramAiHubUnifiedMcpTools),
                getString(R.string.HihigramAiHubUnifiedMcpToolsAbout), "");
        page.text(HihigramFeatureKeys.AI_QUOTE_TEMPLATE,
                getString(R.string.HihigramAiHubUnifiedQuoteTemplate),
                getString(R.string.HihigramAiHubUnifiedQuoteTemplateAbout), "");
        page.action(getString(R.string.HihigramAiHubUnifiedHistory),
                getString(R.string.HihigramAiHubUnifiedHistoryAbout), R.drawable.msg_info,
                a -> showTextDialog(getString(R.string.HihigramAiHubUnifiedHistory),
                        HihigramPrefs.getString(HihigramFeatureKeys.AI_HISTORY_JSON, "[]"), true));
        page.action(getString(R.string.HihigramAiHubUnifiedClearHistory),
                getString(R.string.HihigramAiHubUnifiedClearHistoryAbout), R.drawable.msg_delete,
                a -> {
                    HihigramPrefs.setString(HihigramFeatureKeys.AI_HISTORY_JSON, "[]");
                    toast(R.string.HihigramAiHubUnifiedHistoryCleared);
                });

        page.header(getString(R.string.HihigramAiHubActionsHeader));
        page.action(getString(R.string.HihigramAiHubTestConfigTitle),
                getString(R.string.HihigramAiHubTestConfigAbout),
                R.drawable.msg_settings,
                a -> showValidationDialog());
        page.action(getString(R.string.HihigramAiHubFetchModelsTitle),
                getString(R.string.HihigramAiHubFetchModelsAbout),
                R.drawable.msg_saved,
                a -> fetchModels());
        page.action(getString(R.string.HihigramAiHubExportTitle),
                getString(R.string.HihigramAiHubExportAbout),
                R.drawable.msg_edit,
                a -> showExportDialog());
    }

    @Override
    protected void onPreferenceChanged(String key) {
        try {
            AiConfig.ensureConfigMigrated();
            AiConfig.syncFields();
        } catch (Throwable ignored) {
        }
    }

    private void showTextDialog(String title, String message, boolean allowCopy) {
        Context context = getParentActivity();
        if (context == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(context, getResourceProvider())
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(getString(R.string.OK), null);
        if (allowCopy) {
            builder.setNeutralButton(getString(R.string.Copy), (dialog, which) -> {
                AndroidUtilities.addToClipboard(message);
                Toast.makeText(context, getString(R.string.HihigramAiHubCopied), Toast.LENGTH_SHORT).show();
            });
        }
        showDialog(builder.create());
    }

    private void showValidationDialog() {
        HihigramAiHub.ValidationResult result = HihigramAiHub.validate();
        HihigramAiHub.EndpointInfo endpoint = result.endpoint;
        String none = getString(R.string.HihigramAiHubValidationNone);
        String endpointText = endpoint == null || TextUtils.isEmpty(endpoint.url) ? none : endpoint.url;
        String modelText = endpoint == null || TextUtils.isEmpty(endpoint.model) ? none : endpoint.model;
        String proxyText = TextUtils.isEmpty(HihigramAiHub.getProxyUrl().trim())
                ? none : HihigramAiHub.getProxyUrl().trim();
        int keyCount = endpoint == null ? 0 : HihigramAiHub.getAllKeys(endpoint.rawKey).size();
        StringBuilder message = new StringBuilder();
        message.append(LocaleController.formatString(R.string.HihigramAiHubValidationSummary,
                endpointText, modelText, HihigramAiHub.getApiFormat(), keyCount, proxyText));
        if (result.issues.isEmpty()) {
            message.append("\n\n").append(getString(R.string.HihigramAiHubValidationOk));
        } else {
            for (HihigramAiHub.ValidationIssue issue : result.issues) {
                String text = validationMessage(issue.code);
                if (!TextUtils.isEmpty(issue.detail)) {
                    text = text + "\n" + issue.detail;
                }
                message.append("\n\n")
                        .append(issue.severity == HihigramAiHub.ValidationIssue.SEVERITY_WARNING ? "! " : "x ")
                        .append(text);
            }
        }
        showTextDialog(getString(R.string.HihigramAiHubTestConfigDialogTitle), message.toString(), false);
    }

    private String validationMessage(String code) {
        switch (code) {
            case "no_endpoint":
                return getString(R.string.HihigramAiHubValidationNoEndpoint);
            case "invalid_url":
                return getString(R.string.HihigramAiHubValidationInvalidUrl);
            case "missing_key":
                return getString(R.string.HihigramAiHubValidationMissingKey);
            case "invalid_proxy":
                return getString(R.string.HihigramAiHubValidationInvalidProxy);
            case "invalid_format":
                return getString(R.string.HihigramAiHubValidationInvalidFormat);
            case "invalid_mcp":
                return getString(R.string.HihigramAiHubValidationInvalidMcp);
            case "mcp_disabled":
                return getString(R.string.HihigramAiHubValidationMcpDisabled);
            case "extra_keys_disabled":
                return getString(R.string.HihigramAiHubValidationExtraKeysDisabled);
            default:
                return code;
        }
    }

    private void fetchModels() {
        Context context = getParentActivity();
        if (context == null) {
            return;
        }
        HihigramAiHub.EndpointInfo endpoint = HihigramAiHub.getActiveEndpoint();
        if (endpoint == null || TextUtils.isEmpty(endpoint.url) || TextUtils.isEmpty(endpoint.key)
                || !HihigramAiHub.supportsModelFetch(endpoint)) {
            showTextDialog(getString(R.string.HihigramAiHubFetchModelsErrorTitle),
                    getString(R.string.HihigramAiHubFetchModelsUnavailable), false);
            return;
        }
        final String url = endpoint.url;
        final String key = endpoint.key;
        Utilities.globalQueue.postRunnable(() -> {
            OpenAICompatClient.LlmResponse<List<String>> response;
            try {
                response = OpenAICompatClient.fetchModels(url, key);
            } catch (Throwable t) {
                response = new OpenAICompatClient.LlmResponse<>(null,
                        t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName(), 0, 0);
            }
            final OpenAICompatClient.LlmResponse<List<String>> finalResponse = response;
            AndroidUtilities.runOnUIThread(() -> {
                if (getParentActivity() == null) {
                    return;
                }
                if (finalResponse == null || !finalResponse.isSuccess()) {
                    String error = finalResponse == null || TextUtils.isEmpty(finalResponse.error())
                            ? getString(R.string.HihigramAiHubFetchModelsEmpty) : finalResponse.error();
                    showTextDialog(getString(R.string.HihigramAiHubFetchModelsErrorTitle), error, false);
                    return;
                }
                List<String> models = finalResponse.data();
                if (models == null || models.isEmpty()) {
                    showTextDialog(getString(R.string.HihigramAiHubFetchModelsErrorTitle),
                            getString(R.string.HihigramAiHubFetchModelsEmpty), false);
                    return;
                }
                showModelsDialog(models);
            });
        });
    }

    private void showModelsDialog(List<String> models) {
        Context context = getParentActivity();
        if (context == null) {
            return;
        }
        int count = Math.min(models.size(), 200);
        final CharSequence[] items = new CharSequence[count];
        for (int i = 0; i < count; i++) {
            items[i] = models.get(i);
        }
        AlertDialog dialog = new AlertDialog.Builder(context, getResourceProvider())
                .setTitle(LocaleController.formatString(R.string.HihigramAiHubFetchModelsResultTitle, count))
                .setItems(items, (d, which) -> {
                    if (which >= 0 && which < items.length) {
                        AndroidUtilities.addToClipboard(items[which]);
                        Toast.makeText(context, getString(R.string.HihigramAiHubCopied), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .create();
        showDialog(dialog);
    }

    private void showExportDialog() {
        showTextDialog(getString(R.string.HihigramAiHubExportTitle),
                HihigramAiHub.exportConfigJson(false), true);
    }
}
