package org.telegram.messenger.hihigram;

import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Rule-based local message filter engine for P1-1. */
public final class HihigramMessageFilterEngine {
    public static final String MODE_COLLAPSE = "collapse";
    public static final String MODE_HIDE = "hide";
    public static final String MODE_DIM = "dim";

    private static final Object RULE_CACHE_LOCK = new Object();
    private static String cachedRulesKey;
    private static List<Rule> cachedRules = Collections.emptyList();

    public static final class Rule {
        public String pattern = "";
        public boolean exact;
        public boolean exactWord;
        public boolean translit;
        public boolean regex;
        public boolean caseSensitive;
        public String scope = "all";
        public String mode = MODE_COLLAPSE;
        public String hideMode = MODE_COLLAPSE;
        public String flags = "";
        public String excludeUsers = "";
        public boolean zalgo;

        public boolean matches(String text, String chatKind) {
            return matches(text, chatKind, 0L);
        }

        public boolean matches(String text, String chatKind, long senderId) {
            if (TextUtils.isEmpty(pattern)) {
                return false;
            }
            if (senderId != 0 && isUserExcluded(senderId)) {
                return false;
            }
            if (!scopeAllows(chatKind)) {
                return false;
            }
            String haystack = text == null ? "" : text;
            if (zalgo || isZalgoFilterEnabled()) {
                haystack = stripExcessCombiningMarks(haystack);
            }
            final boolean useTranslit = translit || isTranslitEnabled();
            if (useTranslit) {
                haystack = transliterate(haystack);
            }
            String needle = pattern;
            if (useTranslit) {
                needle = transliterate(needle);
            }
            if (regex) {
                try {
                    return Pattern.compile(needle, regexFlags()).matcher(haystack).find();
                } catch (Exception e) {
                    return false;
                }
            }
            if (!caseSensitive) {
                haystack = haystack.toLowerCase(Locale.ROOT);
                needle = needle.toLowerCase(Locale.ROOT);
            }
            if (exact || exactWord) {
                try {
                    return Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(needle) + "(?![\\p{L}\\p{N}_])",
                            caseSensitive ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(haystack).find();
                } catch (Exception e) {
                    return haystack.contains(needle);
                }
            }
            return haystack.contains(needle);
        }

        private int regexFlags() {
            int value = caseSensitive ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
            if (!TextUtils.isEmpty(flags)) {
                if (flags.indexOf('i') >= 0) {
                    value |= Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
                }
                if (flags.indexOf('m') >= 0) {
                    value |= Pattern.MULTILINE;
                }
                if (flags.indexOf('s') >= 0) {
                    value |= Pattern.DOTALL;
                }
                if (flags.indexOf('u') >= 0) {
                    value |= Pattern.UNICODE_CASE;
                }
            }
            return value;
        }

        public String effectiveMode() {
            if (!TextUtils.isEmpty(mode)) {
                return mode;
            }
            if (!TextUtils.isEmpty(hideMode)) {
                return hideMode;
            }
            return getDefaultMode();
        }

        private boolean isUserExcluded(long senderId) {
            if (senderId == 0 || TextUtils.isEmpty(excludeUsers)) {
                return false;
            }
            String target = String.valueOf(senderId);
            for (String part : excludeUsers.split("[,;\\s]+")) {
                if (target.equals(part.trim())) {
                    return true;
                }
            }
            return false;
        }

        private boolean scopeAllows(String chatKind) {
            if (scope == null || scope.isEmpty() || "all".equalsIgnoreCase(scope.trim())) {
                return true;
            }
            if (chatKind == null || chatKind.isEmpty()) {
                return true;
            }
            for (String part : scope.split("[|,;]")) {
                String value = part.trim();
                if (value.equalsIgnoreCase(chatKind)) {
                    return true;
                }
                if ("bots".equalsIgnoreCase(chatKind) && "private".equalsIgnoreCase(value)) {
                    return true;
                }
            }
            return false;
        }
    }

    private HihigramMessageFilterEngine() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MESSAGE_FILTERS_ENABLED, false);
    }

    public static boolean isTranslitEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MESSAGE_FILTER_TRANSLIT, true);
    }

    public static String getDefaultMode() {
        String mode = HihigramPrefs.getString(HihigramFeatureKeys.MESSAGE_FILTER_HIDE_MODE, MODE_COLLAPSE);
        return normalizeMode(mode, MODE_COLLAPSE);
    }

    public static String getHideMode() {
        return getDefaultMode();
    }

    public static String hideMode() {
        return getDefaultMode();
    }

    public static boolean isZalgoFilterEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MESSAGE_FILTER_ZALGO, false);
    }

    public static boolean isZalgoEnabled() {
        return isZalgoFilterEnabled();
    }

    public static boolean areSpoilersRevealed() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.REVEAL_SPOILERS, false);
    }

    public static boolean showSeconds() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SHOW_MESSAGE_TIME_SECONDS, false);
    }

    public static boolean localEditHistoryEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_EDIT_HISTORY, false);
    }

    public static String transliterate(String text) {
        if (text == null) {
            return "";
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        normalized = normalized.replace('đ', 'd').replace('Đ', 'D');
        return normalized;
    }

    private static String normalizeMode(String mode, String fallback) {
        if (TextUtils.isEmpty(mode)) {
            return fallback;
        }
        String value = mode.trim().toLowerCase(Locale.ROOT);
        if ("collapsed".equals(value)) {
            value = MODE_COLLAPSE;
        } else if ("hidden".equals(value)) {
            value = MODE_HIDE;
        } else if ("dimmed".equals(value)) {
            value = MODE_DIM;
        }
        if (MODE_COLLAPSE.equals(value) || MODE_HIDE.equals(value) || MODE_DIM.equals(value)) {
            return value;
        }
        return fallback;
    }

    public static List<Rule> parseRules() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.MESSAGE_FILTER_RULES, "");
        String key = (raw == null ? "" : raw) + "\u0000" + getDefaultMode() + "\u0000" + isTranslitEnabled();
        synchronized (RULE_CACHE_LOCK) {
            if (key.equals(cachedRulesKey)) {
                return new ArrayList<>(cachedRules);
            }
        }
        List<Rule> parsed = parseRules(raw);
        synchronized (RULE_CACHE_LOCK) {
            cachedRulesKey = key;
            cachedRules = parsed;
        }
        return new ArrayList<>(parsed);
    }

    private static List<Rule> parseRules(String raw) {
        List<Rule> result = new ArrayList<>();
        if (TextUtils.isEmpty(raw)) {
            return result;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[")) {
            try {
                JSONArray array = new JSONArray(trimmed);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject object = array.optJSONObject(i);
                    if (object == null) {
                        continue;
                    }
                    Rule rule = new Rule();
                    String defaultMode = getDefaultMode();
                    rule.pattern = object.optString("pattern", "");
                    rule.exact = object.optBoolean("exact", false);
                    rule.exactWord = object.optBoolean("exactWord", rule.exact);
                    rule.exact = rule.exact || rule.exactWord;
                    rule.translit = object.optBoolean("translit", isTranslitEnabled());
                    rule.regex = object.optBoolean("regex", false);
                    rule.caseSensitive = object.optBoolean("caseSensitive", false);
                    rule.scope = object.optString("scope", "all");
                    String parsedMode = object.optString("mode", object.optString("hideMode", defaultMode));
                    rule.mode = normalizeMode(parsedMode, defaultMode);
                    rule.hideMode = rule.mode;
                    rule.flags = object.optString("flags", "");
                    rule.zalgo = object.optBoolean("zalgo", false);
                    Object excluded = object.opt("excludeUsers");
                    if (excluded instanceof JSONArray) {
                        StringBuilder builder = new StringBuilder();
                        JSONArray excludedArray = (JSONArray) excluded;
                        for (int j = 0; j < excludedArray.length(); j++) {
                            if (builder.length() > 0) {
                                builder.append(',');
                            }
                            builder.append(excludedArray.optString(j, ""));
                        }
                        rule.excludeUsers = builder.toString();
                    } else if (excluded != null) {
                        rule.excludeUsers = String.valueOf(excluded);
                    }
                    if (!rule.pattern.isEmpty()) {
                        result.add(rule);
                    }
                }
                return result;
            } catch (Exception ignored) {
            }
        }
        String defaultMode = getDefaultMode();
        for (String line : raw.split("[\\r\\n]+")) {
            String value = line.trim();
            if (value.isEmpty() || value.startsWith("#")) {
                continue;
            }
            Rule rule = new Rule();
            rule.mode = defaultMode;
            rule.hideMode = defaultMode;
            rule.translit = isTranslitEnabled();
            if (value.startsWith("re:")) {
                rule.pattern = value.substring(3).trim();
                rule.regex = true;
                if (!rule.pattern.isEmpty()) {
                    result.add(rule);
                }
                continue;
            }
            if (value.contains("=")) {
                for (String token : value.split(";")) {
                    String part = token.trim();
                    int eq = part.indexOf('=');
                    if (eq <= 0) {
                        continue;
                    }
                    String key = part.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                    String val = part.substring(eq + 1).trim();
                    switch (key) {
                        case "pattern":
                        case "text":
                            rule.pattern = val;
                            break;
                        case "exact":
                            rule.exact = "true".equalsIgnoreCase(val) || "1".equals(val);
                            if (rule.exact) {
                                rule.exactWord = true;
                            }
                            break;
                        case "exactword":
                        case "exact_word":
                            rule.exactWord = "true".equalsIgnoreCase(val) || "1".equals(val);
                            rule.exact = rule.exactWord;
                            break;
                        case "translit":
                            rule.translit = "true".equalsIgnoreCase(val) || "1".equals(val);
                            break;
                        case "regex":
                            rule.regex = "true".equalsIgnoreCase(val) || "1".equals(val);
                            break;
                        case "case":
                        case "casesensitive":
                        case "case_sensitive":
                            rule.caseSensitive = "true".equalsIgnoreCase(val) || "1".equals(val);
                            break;
                        case "scope":
                            rule.scope = val;
                            break;
                        case "mode":
                        case "hidemode":
                        case "hide_mode":
                            rule.mode = normalizeMode(val, defaultMode);
                            rule.hideMode = rule.mode;
                            break;
                        case "flags":
                            rule.flags = val;
                            break;
                        case "zalgo":
                            rule.zalgo = "true".equalsIgnoreCase(val) || "1".equals(val);
                            break;
                        case "exclude":
                        case "excludeusers":
                        case "exclude_users":
                            rule.excludeUsers = val;
                            break;
                        default:
                            break;
                    }
                }
            } else {
                rule.pattern = value;
            }
            if (!rule.pattern.isEmpty()) {
                result.add(rule);
            }
        }
        return result;
    }

    public static String resolveChatKind(int account, long dialogId) {
        if (dialogId == 0) {
            return "all";
        }
        if (DialogObject.isEncryptedDialog(dialogId)) {
            return "private";
        }
        try {
            TLObject object = MessagesController.getInstance(account).getUserOrChat(dialogId);
            if (object instanceof TLRPC.User) {
                return ((TLRPC.User) object).bot ? "bots" : "private";
            }
            if (object instanceof TLRPC.Chat) {
                return ChatObject.isChannelAndNotMegaGroup((TLRPC.Chat) object) ? "channels" : "groups";
            }
            return DialogObject.isUserDialog(dialogId) ? "private" : "groups";
        } catch (Throwable ignored) {
            return DialogObject.isUserDialog(dialogId) ? "private" : "groups";
        }
    }

    /** Returns the winning rule mode, or null when the text is not filtered. */
    public static String matchMode(String text, String chatKind) {
        return matchMode(text, chatKind, 0L);
    }

    public static String matchMode(String text, String chatKind, long senderId) {
        if (!isEnabled() || TextUtils.isEmpty(text)) {
            return null;
        }
        for (Rule rule : parseRules()) {
            if (rule.matches(text, chatKind, senderId)) {
                return rule.effectiveMode();
            }
        }
        return null;
    }

    public static String matchMode(int account, long dialogId, String text) {
        return matchMode(text, resolveChatKind(account, dialogId), 0L);
    }

    public static String matchMode(int account, long dialogId, String text, long senderId) {
        return matchMode(text, resolveChatKind(account, dialogId), senderId);
    }

    /**
     * Applies local filter rules to visible message text. Returns a Spannable placeholder
     * when a rule matches, otherwise the original text (with zalgo cleanup when enabled).
     */
    public static CharSequence applyFilter(CharSequence text, int account, long dialogId) {
        return applyFilter(text, account, dialogId, 0L);
    }

    public static CharSequence applyFilter(CharSequence text, int account, long dialogId, long senderId) {
        if (TextUtils.isEmpty(text)) {
            return text;
        }
        if (isEnabled()) {
            String chatKind = resolveChatKind(account, dialogId);
            String mode = matchMode(text.toString(), chatKind, senderId);
            if (mode != null) {
                return placeholder();
            }
        }
        if (isZalgoFilterEnabled()) {
            return sanitizeZalgoDisplay(text);
        }
        return text;
    }

    public static SpannableString placeholder() {
        String value = LocaleController.getString(R.string.HihigramFilterHiddenPlaceholder);
        if (TextUtils.isEmpty(value)) {
            value = "Filtered message";
        }
        return new SpannableString(value);
    }

    public static SpannableString hiddenPlaceholder() {
        return placeholder();
    }

    public static CharSequence applyPlaceholder(CharSequence text, int account, long dialogId) {
        return applyFilter(text, account, dialogId);
    }

    public static String sanitizeZalgo(String text) {
        if (!isZalgoFilterEnabled() || text == null) {
            return text;
        }
        return stripExcessCombiningMarks(text);
    }

    private static boolean isCombiningMark(int codePoint) {
        int type = Character.getType(codePoint);
        return type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK;
    }

    private static boolean[] buildKeepMask(String text) {
        boolean[] keep = new boolean[text.length()];
        int marks = 0;
        int i = 0;
        while (i < text.length()) {
            int cp = text.codePointAt(i);
            int count = Character.charCount(cp);
            boolean mark = isCombiningMark(cp);
            if (mark) {
                if (marks < 2) {
                    for (int j = i; j < i + count; j++) {
                        keep[j] = true;
                    }
                }
                marks++;
            } else {
                for (int j = i; j < i + count; j++) {
                    keep[j] = true;
                }
                marks = 0;
            }
            i += count;
        }
        return keep;
    }

    private static String stripExcessCombiningMarks(String text) {
        if (TextUtils.isEmpty(text)) {
            return text;
        }
        boolean[] keep = buildKeepMask(text);
        boolean changed = false;
        for (boolean value : keep) {
            if (!value) {
                changed = true;
                break;
            }
        }
        if (!changed) {
            return text;
        }
        StringBuilder builder = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            if (keep[i]) {
                builder.append(text.charAt(i));
            }
        }
        return builder.toString();
    }

    private static CharSequence sanitizeZalgoDisplay(CharSequence text) {
        if (text == null) {
            return null;
        }
        String raw = text.toString();
        boolean[] keep = buildKeepMask(raw);
        int firstRemoved = -1;
        for (int i = 0; i < keep.length; i++) {
            if (!keep[i]) {
                firstRemoved = i;
                break;
            }
        }
        if (firstRemoved < 0) {
            return text;
        }
        if (!(text instanceof Spanned)) {
            return stripExcessCombiningMarks(raw);
        }
        SpannableStringBuilder builder = new SpannableStringBuilder(text);
        int index = raw.length();
        while (index > 0) {
            while (index > 0 && keep[index - 1]) {
                index--;
            }
            if (index == 0) {
                break;
            }
            int end = index;
            while (index > 0 && !keep[index - 1]) {
                index--;
            }
            builder.delete(index, end);
        }
        return builder;
    }
}
