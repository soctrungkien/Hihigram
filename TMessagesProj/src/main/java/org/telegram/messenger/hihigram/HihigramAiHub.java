package org.telegram.messenger.hihigram;

import android.content.SharedPreferences;
import android.text.TextUtils;

import com.exteragram.messenger.ai.AiConfig;
import com.exteragram.messenger.ai.AiController;
import com.exteragram.messenger.ai.data.Service;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.FileLog;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.llm.LlmConfig;
import xyz.nextalone.nagram.NaConfig;

/**
 * Configuration, key-rotation, proxy and prompt helpers for the P0-5 AI Hub.
 * All values are stored in {@link HihigramPrefs} under {@link HihigramFeatureKeys}
 * constants, so the hub never touches provider storage owned by the AI chat or
 * the Neko LLM translator.
 */
public final class HihigramAiHub {
    private HihigramAiHub() {
    }

    public static final String FORMAT_OPENAI_CHAT = "openai_chat";
    public static final String FORMAT_OPENAI_RESPONSES = "openai_responses";
    public static final String FORMAT_ANTHROPIC = "anthropic";
    public static final String FORMAT_CUSTOM = "custom";

    public static final String ROTATION_ROUND_ROBIN = "round_robin";
    public static final String ROTATION_FAILOVER = "failover";

    public static final String DEFAULT_TRANSLATION_PROMPT =
            "Translate to @toLang: <TEXT>@text</TEXT>\n"
                    + "Output only the translation. Preserve HTML/Markdown formatting, links and code blocks.";

    public static final String DEFAULT_STT_POSTPROCESS_PROMPT =
            "Clean up the following speech transcript. Fix punctuation and capitalization, remove filler words "
                    + "and repetitions, keep the original meaning and language. Return only the cleaned text:\n\n@text";

    private static final String KEY_LAST_FAILURE_AT = "HihigramAiKeyLastFailureAt";
    private static final String KEY_LAST_FAILURE_HINT = "HihigramAiKeyLastFailureHint";
    private static final String KEY_LAST_SUCCESS_AT = "HihigramAiKeyLastSuccessAt";

    private static final Object ROTATION_LOCK = new Object();
    private static final int MAX_PROXIED_CLIENTS = 8;
    private static final Map<String, OkHttpClient> PROXIED_CLIENTS = new ConcurrentHashMap<>();

    // ---------------------------------------------------------------------
    // Generic preference helpers
    // ---------------------------------------------------------------------

    /** Returns the stored override, or {@code null} when the key was never written. */
    public static Boolean getStoredBool(String key) {
        SharedPreferences prefs = HihigramPrefs.get();
        if (prefs == null) {
            return null;
        }
        try {
            if (!prefs.contains(key)) {
                return null;
            }
            return prefs.getBoolean(key, false);
        } catch (ClassCastException ignored) {
            return null;
        }
    }

    // ---------------------------------------------------------------------
    // Key rotation
    // ---------------------------------------------------------------------

    public static boolean isMultiKeyEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AI_MULTI_KEY_ENABLED, false);
    }

    public static String getRotationMode() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.AI_KEY_ROTATION_MODE, ROTATION_ROUND_ROBIN);
        return ROTATION_FAILOVER.equals(raw) ? ROTATION_FAILOVER : ROTATION_ROUND_ROBIN;
    }

    public static List<String> getExtraKeys() {
        List<String> result = new ArrayList<>();
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.AI_EXTRA_KEYS, "");
        for (String key : parseKeyList(raw)) {
            if (!result.contains(key)) {
                result.add(key);
            }
        }
        return result;
    }

    public static String getExtraKeysRaw() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.AI_EXTRA_KEYS, "");
        return raw == null ? "" : raw;
    }

    /** Parses newline- and/or comma-separated keys, trimming blanks and keeping order. */
    public static List<String> parseKeyList(String raw) {
        List<String> result = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return result;
        }
        for (String part : raw.split("[,\\r\\n]+")) {
            String key = part.trim();
            if (!key.isEmpty() && !result.contains(key)) {
                result.add(key);
            }
        }
        return result;
    }

    /** Combines a primary key (which may itself contain commas) with extra keys. */
    public static List<String> parseKeys(String baseKey, String extraKeysRaw) {
        Set<String> result = new LinkedHashSet<>();
        result.addAll(parseKeyList(baseKey));
        result.addAll(parseKeyList(extraKeysRaw));
        return new ArrayList<>(result);
    }

    public static List<String> getAllKeys(String primaryKey) {
        return parseKeys(primaryKey, getExtraKeysRaw());
    }

    private static String resolveExtraKeys(String extraKeysPrefOrRaw) {
        if (extraKeysPrefOrRaw == null || extraKeysPrefOrRaw.isEmpty()) {
            return getExtraKeysRaw();
        }
        if (extraKeysPrefOrRaw.indexOf('\n') >= 0 || extraKeysPrefOrRaw.indexOf('\r') >= 0
                || extraKeysPrefOrRaw.indexOf(',') >= 0) {
            return extraKeysPrefOrRaw;
        }
        return HihigramPrefs.getString(extraKeysPrefOrRaw, "");
    }

    /**
     * Picks the next key from {@code baseKey} plus the extra keys stored under
     * {@code extraKeysPref}. Round-robin advances the persisted index on every call;
     * failover keeps the current key until {@link #recordKeyFailure(String)} rotates it.
     */
    public static String getRotatingKey(String baseKey, String extraKeysPref, String indexPref) {
        String extraRaw = resolveExtraKeys(extraKeysPref);
        String indexKey = TextUtils.isEmpty(indexPref) ? HihigramFeatureKeys.AI_KEY_ROTATION_INDEX : indexPref;
        synchronized (ROTATION_LOCK) {
            List<String> keys = parseKeys(baseKey, extraRaw);
            if (keys.isEmpty()) {
                return "";
            }
            if (keys.size() == 1) {
                return keys.get(0);
            }
            int index = HihigramPrefs.getInt(indexKey, 0);
            if (index < 0) {
                index = 0;
            }
            int selected = index % keys.size();
            if (ROTATION_FAILOVER.equals(getRotationMode())) {
                return keys.get(selected);
            }
            HihigramPrefs.setInt(indexKey, (selected + 1) % keys.size());
            return keys.get(selected);
        }
    }

    /** Compatibility helper: returns the first key unless multi-key rotation is enabled. */
    public static String nextKey(String primaryKey) {
        List<String> keys = getAllKeys(primaryKey);
        if (keys.isEmpty()) {
            return "";
        }
        if (!isMultiKeyEnabled() || keys.size() == 1) {
            return keys.get(0);
        }
        return getRotatingKey(primaryKey, HihigramFeatureKeys.AI_EXTRA_KEYS, HihigramFeatureKeys.AI_KEY_ROTATION_INDEX);
    }

    /** Alias used by request code that wants a fresh key for a new attempt. */
    public static String nextRotatingKey(String primaryKey) {
        return nextKey(primaryKey);
    }

    public static void recordKeyFailure(String key) {
        long now = System.currentTimeMillis();
        HihigramPrefs.setLong(KEY_LAST_FAILURE_AT, now);
        if (!TextUtils.isEmpty(key)) {
            HihigramPrefs.setString(KEY_LAST_FAILURE_HINT, maskKey(key));
        }
        if (isMultiKeyEnabled() && ROTATION_FAILOVER.equals(getRotationMode())) {
            synchronized (ROTATION_LOCK) {
                int index = HihigramPrefs.getInt(HihigramFeatureKeys.AI_KEY_ROTATION_INDEX, 0);
                HihigramPrefs.setInt(HihigramFeatureKeys.AI_KEY_ROTATION_INDEX, Math.max(0, index) + 1);
            }
        }
    }

    public static void recordKeySuccess(String key) {
        HihigramPrefs.setLong(KEY_LAST_SUCCESS_AT, System.currentTimeMillis());
    }

    // Keep short aliases matching the wording used by other ports.
    public static void recordFailure(String key) {
        recordKeyFailure(key);
    }

    public static void recordSuccess(String key) {
        recordKeySuccess(key);
    }

    public static String getLastKeyStatus() {
        return "lastSuccessAt=" + HihigramPrefs.getLong(KEY_LAST_SUCCESS_AT, 0L)
                + "; lastFailureAt=" + HihigramPrefs.getLong(KEY_LAST_FAILURE_AT, 0L)
                + "; lastFailureKey=" + HihigramPrefs.getString(KEY_LAST_FAILURE_HINT, "");
    }

    public static String maskKey(String key) {
        if (key == null) {
            return "";
        }
        String trimmed = key.trim();
        if (trimmed.length() <= 4) {
            return "***";
        }
        return "***" + trimmed.substring(trimmed.length() - 4);
    }

    // ---------------------------------------------------------------------
    // API format
    // ---------------------------------------------------------------------

    public static boolean isSupportedApiFormat(String format) {
        return FORMAT_OPENAI_CHAT.equals(format)
                || FORMAT_OPENAI_RESPONSES.equals(format)
                || FORMAT_ANTHROPIC.equals(format)
                || FORMAT_CUSTOM.equals(format);
    }

    public static String normalizeApiFormat(String format) {
        return isSupportedApiFormat(format) ? format : FORMAT_OPENAI_CHAT;
    }

    public static String getStoredApiFormat() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.AI_API_FORMAT, FORMAT_OPENAI_CHAT);
        return raw == null ? FORMAT_OPENAI_CHAT : raw;
    }

    public static String getApiFormat() {
        return normalizeApiFormat(getStoredApiFormat());
    }

    public static String getEndpointPath(String apiFormat) {
        switch (normalizeApiFormat(apiFormat)) {
            case FORMAT_OPENAI_RESPONSES:
                return "/responses";
            case FORMAT_ANTHROPIC:
                return "/messages";
            case FORMAT_CUSTOM:
                return "";
            case FORMAT_OPENAI_CHAT:
            default:
                return "/chat/completions";
        }
    }

    /** Resolves the endpoint URL for the selected API format, preserving query parameters. */
    public static String resolveEndpointUrl(String baseUrl, String apiFormat) {
        if (TextUtils.isEmpty(baseUrl)) {
            return "";
        }
        String trimmed = baseUrl.trim();
        String format = normalizeApiFormat(apiFormat);
        if (FORMAT_CUSTOM.equals(format)) {
            return trimmed;
        }
        HttpUrl url = HttpUrl.parse(trimmed);
        if (url == null) {
            return trimmed;
        }
        String path = url.encodedPath();
        while (path.endsWith("/") && !path.isEmpty()) {
            path = path.substring(0, path.length() - 1);
        }
        String lower = path.toLowerCase(Locale.ROOT);
        boolean hasChat = lower.endsWith("/chat/completions");
        boolean hasResponses = lower.endsWith("/responses");
        boolean hasMessages = lower.endsWith("/messages");
        if (FORMAT_OPENAI_CHAT.equals(format)) {
            if (hasChat) {
                return url.toString();
            }
            if (hasResponses) {
                path = path.substring(0, path.length() - "/responses".length());
            } else if (hasMessages) {
                path = path.substring(0, path.length() - "/messages".length());
            }
            path += "/chat/completions";
        } else if (FORMAT_OPENAI_RESPONSES.equals(format)) {
            if (hasResponses) {
                return url.toString();
            }
            if (hasChat) {
                path = path.substring(0, path.length() - "/chat/completions".length());
            } else if (hasMessages) {
                path = path.substring(0, path.length() - "/messages".length());
            }
            path += "/responses";
        } else if (FORMAT_ANTHROPIC.equals(format)) {
            if (hasMessages) {
                return url.toString();
            }
            if (hasChat) {
                path = path.substring(0, path.length() - "/chat/completions".length());
            } else if (hasResponses) {
                path = path.substring(0, path.length() - "/responses".length());
            }
            path += "/messages";
        }
        return url.newBuilder().encodedPath(path).build().toString();
    }

    // ---------------------------------------------------------------------
    // Generation overrides (fall back to the existing AI chat options)
    // ---------------------------------------------------------------------

    public static boolean isStreamingEnabled() {
        Boolean stored = getStoredBool(HihigramFeatureKeys.AI_STREAMING);
        if (stored != null) {
            return stored;
        }
        try {
            return AiConfig.responseStreamingConfig.Bool();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isInsertAsQuoteEnabled() {
        Boolean stored = getStoredBool(HihigramFeatureKeys.AI_INSERT_AS_QUOTE);
        if (stored != null) {
            return stored;
        }
        try {
            return AiConfig.insertAsQuoteConfig.Bool();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isSaveHistoryEnabled() {
        Boolean stored = getStoredBool(HihigramFeatureKeys.AI_SAVE_HISTORY);
        if (stored != null) {
            return stored;
        }
        try {
            return AiConfig.saveHistoryConfig.Bool();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static boolean isStreaming() {
        return isStreamingEnabled();
    }

    public static boolean insertAsQuote() {
        return isInsertAsQuoteEnabled();
    }

    public static boolean saveHistory() {
        return isSaveHistoryEnabled();
    }

    // ---------------------------------------------------------------------
    // Proxy / base URL
    // ---------------------------------------------------------------------

    public static String getProxyUrl() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.AI_PROXY_URL, "");
        return raw == null ? "" : raw;
    }

    public static final class ProxyInfo {
        public final Proxy proxy;
        public final String scheme;
        public final String host;
        public final int port;

        ProxyInfo(Proxy proxy, String scheme, String host, int port) {
            this.proxy = proxy;
            this.scheme = scheme;
            this.host = host;
            this.port = port;
        }
    }

    public static ProxyInfo parseProxyInfo(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String value = raw.trim();
        if (value.indexOf("://") < 0) {
            value = "http://" + value;
        }
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null ? "http" : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost();
            if (TextUtils.isEmpty(host)) {
                return null;
            }
            int port = uri.getPort();
            Proxy.Type type;
            if (scheme.startsWith("socks")) {
                type = Proxy.Type.SOCKS;
                if (port <= 0) {
                    port = 1080;
                }
            } else if ("http".equals(scheme) || "https".equals(scheme)) {
                type = Proxy.Type.HTTP;
                if (port <= 0) {
                    port = "https".equals(scheme) ? 443 : 8080;
                }
            } else {
                return null;
            }
            if (port < 1 || port > 65535) {
                return null;
            }
            InetSocketAddress address = InetSocketAddress.createUnresolved(host, port);
            return new ProxyInfo(new Proxy(type, address), scheme, host, port);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static Proxy parseProxy(String raw) {
        ProxyInfo info = parseProxyInfo(raw);
        return info == null ? null : info.proxy;
    }

    public static Proxy getProxy() {
        return parseProxy(getProxyUrl());
    }

    public static boolean isValidProxyUrl(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return true;
        }
        return parseProxyInfo(raw) != null;
    }

    public static OkHttpClient.Builder applyProxy(OkHttpClient.Builder builder) {
        if (builder != null) {
            Proxy proxy = getProxy();
            if (proxy != null) {
                builder.proxy(proxy);
            }
        }
        return builder;
    }

    /** Returns {@code base} unchanged when no proxy is configured, or a cached proxied copy. */
    public static OkHttpClient getProxiedClient(OkHttpClient base) {
        if (base == null) {
            return null;
        }
        String raw = getProxyUrl().trim();
        ProxyInfo info = parseProxyInfo(raw);
        if (info == null) {
            return base;
        }
        String cacheKey = Integer.toHexString(System.identityHashCode(base)) + "|" + raw;
        OkHttpClient cached = PROXIED_CLIENTS.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        OkHttpClient proxied = base.newBuilder().proxy(info.proxy).build();
        if (PROXIED_CLIENTS.size() >= MAX_PROXIED_CLIENTS) {
            PROXIED_CLIENTS.clear();
        }
        PROXIED_CLIENTS.put(cacheKey, proxied);
        return proxied;
    }

    // ---------------------------------------------------------------------
    // Translation prompt
    // ---------------------------------------------------------------------

    public static String getCustomTranslationPrompt() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.AI_TRANSLATION_PROMPT, "");
        return raw == null ? "" : raw.trim();
    }

    public static String getTranslationPrompt(String fallback) {
        String custom = getCustomTranslationPrompt();
        return custom.isEmpty() ? fallback : custom;
    }

    public static String getEffectiveTranslationPrompt() {
        return getTranslationPrompt(DEFAULT_TRANSLATION_PROMPT);
    }

    public static String buildTranslationPrompt(String text, String targetLanguage) {
        return applyPromptTemplate(getEffectiveTranslationPrompt(), text, targetLanguage);
    }

    public static String buildTranslationPrompt(String template, String text, String targetLanguage) {
        String effective = template == null || template.trim().isEmpty()
                ? getEffectiveTranslationPrompt() : template;
        return applyPromptTemplate(effective, text, targetLanguage);
    }

    private static String applyPromptTemplate(String template, String text, String targetLanguage) {
        String result = template == null ? "" : template;
        String safeText = text == null ? "" : text;
        if (!TextUtils.isEmpty(targetLanguage)) {
            String lang = targetLanguage.trim();
            result = result.replace("@toLang", lang)
                    .replace("{{toLang}}", lang).replace("{toLang}", lang)
                    .replace("{{lang}}", lang).replace("{lang}", lang)
                    .replace("{{to}}", lang).replace("{to}", lang)
                    .replace("@lang", lang);
        }
        boolean replaced = false;
        String[][] textTokens = {
                {"@text", "1"}, {"{{text}}", "1"}, {"{text}", "1"}, {"{{transcript}}", "1"},
                {"{transcript}", "1"}, {"@transcript", "1"}, {"{{content}}", "1"}, {"{content}", "1"}
        };
        for (String[] token : textTokens) {
            if (result.contains(token[0])) {
                result = result.replace(token[0], safeText);
                replaced = true;
            }
        }
        if (!replaced) {
            if (!result.isEmpty() && !result.endsWith("\n")) {
                result += "\n\n";
            }
            result += safeText;
        }
        return result;
    }

    // ---------------------------------------------------------------------
    // MCP servers
    // ---------------------------------------------------------------------

    public static boolean isMcpEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AI_MCP_ENABLED, false);
    }

    public static List<String> getInvalidMcpLines() {
        List<String> invalid = new ArrayList<>();
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.AI_MCP_SERVERS, "");
        if (raw == null || raw.isEmpty()) {
            return invalid;
        }
        for (String line : raw.split("[\\r\\n]+")) {
            String value = line.trim();
            if (value.isEmpty() || value.startsWith("#")) {
                continue;
            }
            int split = value.indexOf('=');
            if (split <= 0 || split == value.length() - 1) {
                invalid.add(value);
                continue;
            }
            String name = value.substring(0, split).trim();
            String url = value.substring(split + 1).trim();
            if (name.isEmpty() || !(url.startsWith("http://") || url.startsWith("https://"))
                    || HttpUrl.parse(url) == null) {
                invalid.add(value);
            }
        }
        return invalid;
    }

    public static List<String[]> parseMcpServers(String raw) {
        List<String[]> result = new ArrayList<>();
        if (raw == null || raw.isEmpty()) {
            return result;
        }
        for (String line : raw.split("[\\r\\n]+")) {
            String value = line.trim();
            if (value.isEmpty() || value.startsWith("#")) {
                continue;
            }
            int split = value.indexOf('=');
            if (split <= 0 || split == value.length() - 1) {
                continue;
            }
            String name = value.substring(0, split).trim();
            String url = value.substring(split + 1).trim();
            if (!name.isEmpty() && (url.startsWith("http://") || url.startsWith("https://"))
                    && HttpUrl.parse(url) != null) {
                result.add(new String[]{name, url});
            }
        }
        return result;
    }

    public static List<String[]> getMcpServers() {
        return parseMcpServers(HihigramPrefs.getString(HihigramFeatureKeys.AI_MCP_SERVERS, ""));
    }

    public static List<String[]> getEnabledMcpServers() {
        return isMcpEnabled() ? getMcpServers() : Collections.emptyList();
    }

    // ---------------------------------------------------------------------
    // STT post-processing prompt
    // ---------------------------------------------------------------------

    public static boolean isSttPostprocessEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AI_STT_POSTPROCESS, false);
    }

    public static boolean shouldPostprocessTranscript() {
        return isSttPostprocessEnabled();
    }

    public static String getSttPostprocessPrompt(String fallback) {
        String custom = HihigramPrefs.getString(HihigramFeatureKeys.AI_STT_POSTPROCESS_PROMPT, "");
        if (custom == null || custom.trim().isEmpty()) {
            return fallback;
        }
        return custom;
    }

    public static String getEffectiveSttPostprocessPrompt() {
        return getSttPostprocessPrompt(DEFAULT_STT_POSTPROCESS_PROMPT).trim();
    }

    /** Wraps a transcript in the effective AI post-processing prompt. */
    public static String buildPostprocessPrompt(String transcript) {
        return applyPromptTemplate(getEffectiveSttPostprocessPrompt(),
                transcript == null ? "" : transcript, "");
    }

    /** Returns the raw transcript when post-processing is disabled, otherwise the wrapped prompt. */
    public static String getSttPostprocessRequest(String transcript) {
        String safe = transcript == null ? "" : transcript;
        return isSttPostprocessEnabled() ? buildPostprocessPrompt(safe) : safe;
    }

    // ---------------------------------------------------------------------
    // Active endpoint resolution
    // ---------------------------------------------------------------------

    public static final class EndpointInfo {
        public final String source;
        public final String url;
        public final String model;
        public final String key;
        public final String rawKey;
        public final int protocol;

        public EndpointInfo(String source, String url, String model, String key, String rawKey, int protocol) {
            this.source = source == null ? "" : source;
            this.url = url == null ? "" : url;
            this.model = model == null ? "" : model;
            this.key = key == null ? "" : key;
            this.rawKey = rawKey == null ? "" : rawKey;
            this.protocol = protocol;
        }
    }

    /** Best-effort resolution of the endpoint used by the AI chat or shared LLM provider. */
    public static EndpointInfo getActiveEndpoint() {
        try {
            if (AiConfig.useLlmProvider) {
                int preset = NaConfig.INSTANCE.getLlmProviderPreset().Int();
                String url = LlmConfig.getEffectiveBaseUrl(preset);
                String model = LlmConfig.getEffectiveModelName(preset);
                String rawKey = LlmConfig.getApiKeyConfigItem(preset).String();
                if (rawKey == null) {
                    rawKey = "";
                }
                List<String> keys = parseKeys(rawKey, "");
                String first = keys.isEmpty() ? "" : keys.get(0);
                return new EndpointInfo("llm_provider", url, model, first, rawKey, Service.PROTOCOL_OPENAI);
            }
        } catch (Throwable t) {
            FileLog.e("HihigramAiHub: failed to read LLM provider endpoint", t);
        }
        try {
            Service service = AiController.getInstance().getSelected();
            if (service != null) {
                String rawKey = service.getKey() == null ? "" : service.getKey();
                List<String> keys = parseKeys(rawKey, "");
                String first = keys.isEmpty() ? "" : keys.get(0);
                return new EndpointInfo("ai_chat", service.getUrl(), service.getModel(), first,
                        rawKey, service.getProtocol());
            }
        } catch (Throwable t) {
            FileLog.e("HihigramAiHub: failed to read AI chat endpoint", t);
        }
        return null;
    }

    public static boolean supportsModelFetch(EndpointInfo endpoint) {
        if (endpoint == null) {
            return false;
        }
        if (endpoint.protocol != Service.PROTOCOL_OPENAI) {
            return false;
        }
        String format = getApiFormat();
        return FORMAT_OPENAI_CHAT.equals(format) || FORMAT_OPENAI_RESPONSES.equals(format);
    }

    private static boolean isValidHttpUrl(String url) {
        if (TextUtils.isEmpty(url)) {
            return false;
        }
        HttpUrl parsed = HttpUrl.parse(url.trim());
        return parsed != null
                && ("http".equals(parsed.scheme()) || "https".equals(parsed.scheme()))
                && !TextUtils.isEmpty(parsed.host());
    }

    // ---------------------------------------------------------------------
    // Validation
    // ---------------------------------------------------------------------

    public static final class ValidationIssue {
        public static final int SEVERITY_ERROR = 0;
        public static final int SEVERITY_WARNING = 1;

        public final int severity;
        public final String code;
        public final String detail;

        ValidationIssue(int severity, String code, String detail) {
            this.severity = severity;
            this.code = code;
            this.detail = detail == null ? "" : detail;
        }
    }

    public static final class ValidationResult {
        public final EndpointInfo endpoint;
        public final List<ValidationIssue> issues = new ArrayList<>();

        ValidationResult(EndpointInfo endpoint) {
            this.endpoint = endpoint;
        }

        void addError(String code, String detail) {
            issues.add(new ValidationIssue(ValidationIssue.SEVERITY_ERROR, code, detail));
        }

        void addWarning(String code, String detail) {
            issues.add(new ValidationIssue(ValidationIssue.SEVERITY_WARNING, code, detail));
        }

        public boolean hasErrors() {
            for (ValidationIssue issue : issues) {
                if (issue.severity == ValidationIssue.SEVERITY_ERROR) {
                    return true;
                }
            }
            return false;
        }

        public boolean isValid() {
            return !hasErrors();
        }

        public String firstErrorCode() {
            for (ValidationIssue issue : issues) {
                if (issue.severity == ValidationIssue.SEVERITY_ERROR) {
                    return issue.code;
                }
            }
            return "ok";
        }
    }

    public static ValidationResult validate() {
        EndpointInfo endpoint = getActiveEndpoint();
        ValidationResult result = new ValidationResult(endpoint);
        if (endpoint == null) {
            result.addError("no_endpoint", "");
        } else {
            if (!isValidHttpUrl(endpoint.url)) {
                result.addError("invalid_url", endpoint.url);
            }
            if (getAllKeys(endpoint.rawKey).isEmpty()) {
                result.addError("missing_key", "");
            }
        }
        String rawFormat = getStoredApiFormat();
        if (!isSupportedApiFormat(rawFormat)) {
            result.addError("invalid_format", rawFormat);
        }
        String proxyRaw = getProxyUrl().trim();
        if (!proxyRaw.isEmpty() && !isValidProxyUrl(proxyRaw)) {
            result.addError("invalid_proxy", proxyRaw);
        }
        if (isMcpEnabled()) {
            List<String> invalidMcp = getInvalidMcpLines();
            if (!invalidMcp.isEmpty()) {
                result.addError("invalid_mcp", invalidMcp.get(0));
            }
        } else if (!getMcpServers().isEmpty() || !getInvalidMcpLines().isEmpty()) {
            result.addWarning("mcp_disabled", "");
        }
        if (!isMultiKeyEnabled() && !getExtraKeys().isEmpty()) {
            result.addWarning("extra_keys_disabled", "");
        }
        return result;
    }

    /**
     * Legacy compact validator returning a short status code: ok, missing_key,
     * invalid_proxy, invalid_format or invalid_mcp.
     */
    public static String validateConfiguration(String primaryKey) {
        String key = primaryKey;
        if (key == null || key.trim().isEmpty()) {
            EndpointInfo endpoint = getActiveEndpoint();
            if (endpoint != null) {
                key = endpoint.rawKey;
            }
        }
        if (getAllKeys(key).isEmpty()) {
            return "missing_key";
        }
        String proxyRaw = getProxyUrl().trim();
        if (!proxyRaw.isEmpty() && !isValidProxyUrl(proxyRaw)) {
            return "invalid_proxy";
        }
        if (!isSupportedApiFormat(getStoredApiFormat())) {
            return "invalid_format";
        }
        if (isMcpEnabled() && !getInvalidMcpLines().isEmpty()) {
            return "invalid_mcp";
        }
        return "ok";
    }

    public static String validateConfiguration() {
        return validate().firstErrorCode();
    }

    // ---------------------------------------------------------------------
    // JSON export
    // ---------------------------------------------------------------------

    public static String exportConfigJson() {
        return exportConfigJson(false);
    }

    public static String exportConfigJson(boolean includeSecrets) {
        try {
            JSONObject root = new JSONObject();
            root.put("version", 1);

            EndpointInfo endpoint = getActiveEndpoint();
            JSONObject endpointJson = new JSONObject();
            if (endpoint != null) {
                endpointJson.put("source", endpoint.source);
                endpointJson.put("url", endpoint.url);
                endpointJson.put("model", endpoint.model);
                endpointJson.put("apiProtocol", endpoint.protocol);
                endpointJson.put("key", includeSecrets ? endpoint.rawKey : maskKey(endpoint.key));
            }
            root.put("endpoint", endpointJson);

            JSONObject provider = new JSONObject();
            provider.put("apiFormat", getApiFormat());
            provider.put("proxyUrl", getProxyUrl().trim());
            root.put("provider", provider);

            JSONObject keys = new JSONObject();
            keys.put("multiKeyEnabled", isMultiKeyEnabled());
            keys.put("rotationMode", getRotationMode());
            List<String> extraKeys = getExtraKeys();
            keys.put("extraKeyCount", extraKeys.size());
            JSONArray extraArray = new JSONArray();
            for (String extra : extraKeys) {
                extraArray.put(includeSecrets ? extra : maskKey(extra));
            }
            keys.put("extraKeys", extraArray);
            keys.put("lastKeyStatus", getLastKeyStatus());
            root.put("keys", keys);

            JSONObject generation = new JSONObject();
            generation.put("streaming", isStreamingEnabled());
            generation.put("insertAsQuote", isInsertAsQuoteEnabled());
            generation.put("saveHistory", isSaveHistoryEnabled());
            root.put("generation", generation);

            JSONObject translation = new JSONObject();
            translation.put("customPrompt", !getCustomTranslationPrompt().isEmpty());
            translation.put("effectivePrompt", getEffectiveTranslationPrompt());
            root.put("translation", translation);

            JSONObject mcp = new JSONObject();
            mcp.put("enabled", isMcpEnabled());
            JSONArray servers = new JSONArray();
            for (String[] server : getMcpServers()) {
                JSONObject item = new JSONObject();
                item.put("name", server[0]);
                item.put("url", server[1]);
                servers.put(item);
            }
            mcp.put("servers", servers);
            mcp.put("invalidLines", getInvalidMcpLines().size());
            root.put("mcp", mcp);

            JSONObject stt = new JSONObject();
            stt.put("enabled", isSttPostprocessEnabled());
            stt.put("customPrompt", !getSttPostprocessPrompt("").isEmpty());
            stt.put("effectivePrompt", getEffectiveSttPostprocessPrompt());
            root.put("sttPostprocess", stt);

            return root.toString(2);
        } catch (Exception e) {
            FileLog.e("HihigramAiHub: failed to export config", e);
            return "{}";
        }
    }
}
