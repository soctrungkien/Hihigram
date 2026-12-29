package org.telegram.messenger.hihigram;

import android.net.Uri;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Offline ClearUrls/AdGuard-style link cleaner. Tracks rules in code plus
 * optional user lines: param:name, block:host, keep:param, host:domain.
 */
public final class HihigramLinkCleaner {
    private static final Set<String> TRACKING_PARAMS = new HashSet<>(Arrays.asList(
            "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id", "utm_name",
            "fbclid", "gclid", "gclsrc", "dclid", "gbraid", "wbraid", "msclkid", "twclid", "igshid",
            "mc_cid", "mc_eid", "yclid", "_hsenc", "_hsmi", "mkt_tok", "vero_conv", "vero_id",
            "oly_anon_id", "oly_enc_id", "rb_clickid", "s_cid", "wickedid", "yclid", "si", "spm",
            "ref_src", "ref_url", "feature", "trk", "trkCampaign", "sc_channel", "sc_campaign"));

    private static final Set<String> AD_HOSTS = new HashSet<>(Arrays.asList(
            "doubleclick.net", "googleadservices.com", "googlesyndication.com", "adservice.google.com",
            "ads.google.com", "adclick.g.doubleclick.net", "pagead2.googlesyndication.com",
            "amazon-adsystem.com", "ads.yahoo.com", "advertising.com", "taboola.com", "outbrain.com",
            "criteo.com", "criteo.net", "adsrvr.org", "adnxs.com", "rubiconproject.com",
            "pubmatic.com", "openx.net", "quantserve.com", "scorecardresearch.com"));

    private HihigramLinkCleaner() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LINK_CLEANER_ENABLED, false);
    }

    public static boolean cleanOnOpen() {
        return isEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.LINK_CLEANER_ON_OPEN, true);
    }

    public static boolean cleanOnPaste() {
        return isEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.LINK_CLEANER_ON_PASTE, false);
    }

    public static boolean resolveShortLinks() {
        return isEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.LINK_CLEANER_RESOLVE_SHORT, false);
    }

    public static boolean blockAds() {
        return isEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.LINK_CLEANER_BLOCK_ADS, false);
    }

    public static boolean logEnabled() {
        return isEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.LINK_CLEANER_LOG, false);
    }

    public static boolean isAdHost(String host) {
        if (TextUtils.isEmpty(host)) {
            return false;
        }
        String lower = host.toLowerCase(Locale.ROOT);
        for (String blocked : AD_HOSTS) {
            if (lower.equals(blocked) || lower.endsWith("." + blocked)) {
                return true;
            }
        }
        for (String line : customRules()) {
            if (line.startsWith("block:")) {
                String suffix = line.substring(6).toLowerCase(Locale.ROOT);
                if (lower.equals(suffix) || lower.endsWith("." + suffix)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<String> customRules() {
        List<String> rules = new ArrayList<>();
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.LINK_CLEANER_CUSTOM_RULES, "");
        if (TextUtils.isEmpty(raw)) {
            return rules;
        }
        for (String line : raw.split("[\\r\\n;]+")) {
            String value = line.trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty() && !value.startsWith("#")) {
                rules.add(value);
            }
        }
        return rules;
    }

    private static boolean shouldDropParam(Uri uri, String name) {
        if (name == null) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String line : customRules()) {
            if (line.equals("keep:" + lower)) {
                return false;
            }
            if (line.equals("param:" + lower)) {
                return true;
            }
        }
        return TRACKING_PARAMS.contains(name) || TRACKING_PARAMS.contains(lower)
                || lower.startsWith("utm_") || lower.startsWith("mc_");
    }

    private static boolean shouldKeepHostUntouched(Uri uri) {
        String scheme = uri.getScheme();
        if (scheme == null) {
            return true;
        }
        scheme = scheme.toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            return true;
        }
        for (String line : customRules()) {
            if (line.startsWith("host:") || line.startsWith("domain:") || line.startsWith("domain=")) {
                int colon = line.indexOf(':');
                String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
                String target = line.startsWith("domain=") ? line.substring(7)
                        : line.substring(colon + 1);
                if (!target.isEmpty() && (host.equals(target) || host.endsWith("." + target))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Returns null when the URL should be blocked as an ad host. */
    public static String cleanForOpen(String url) {
        if (!cleanOnOpen() || TextUtils.isEmpty(url)) {
            return url;
        }
        Uri uri;
        try {
            uri = Uri.parse(url);
        } catch (Exception e) {
            return url;
        }
        if (blockAds() && isAdHost(uri.getHost())) {
            log("blocked " + uri.getHost());
            return null;
        }
        return cleanUriInternal(uri).toString();
    }

    public static String cleanForPaste(String text) {
        if (!cleanOnPaste() || TextUtils.isEmpty(text)) {
            return text;
        }
        String trimmed = text.trim();
        if (!(trimmed.startsWith("http://") || trimmed.startsWith("https://"))) {
            return text;
        }
        try {
            Uri uri = Uri.parse(trimmed);
            if (blockAds() && isAdHost(uri.getHost())) {
                log("blocked " + uri.getHost());
                return null;
            }
            String original = uri.toString();
            String cleaned = cleanUriInternal(uri).toString();
            if (!cleaned.equals(original)) {
                log("cleaned " + original + " -> " + cleaned);
            }
            return cleaned;
        } catch (Exception e) {
            return text;
        }
    }

    public static Uri cleanUri(Uri uri) {
        if (uri == null || !isEnabled()) {
            return uri;
        }
        return cleanUriInternal(uri);
    }

    private static Uri cleanUriInternal(Uri uri) {
        if (uri == null || shouldKeepHostUntouched(uri)) {
            return uri;
        }
        Set<String> names;
        try {
            names = uri.getQueryParameterNames();
        } catch (Exception e) {
            return uri;
        }
        if (names == null || names.isEmpty()) {
            return uri;
        }
        boolean changed = false;
        Uri.Builder builder = uri.buildUpon().clearQuery();
        for (String name : names) {
            if (shouldDropParam(uri, name)) {
                changed = true;
                continue;
            }
            List<String> values = uri.getQueryParameters(name);
            if (values == null || values.isEmpty()) {
                builder.appendQueryParameter(name, null);
            } else {
                for (String value : values) {
                    builder.appendQueryParameter(name, value);
                }
            }
        }
        return changed ? builder.build() : uri;
    }

    public static void log(String message) {
        if (!logEnabled() || TextUtils.isEmpty(message)) {
            return;
        }
        String previous = HihigramPrefs.getString("HihigramLinkCleanerRecent", "");
        String line = System.currentTimeMillis() + " " + message;
        String next = previous == null || previous.isEmpty() ? line : line + "\n" + previous;
        String[] lines = next.split("\n");
        StringBuilder kept = new StringBuilder();
        for (int i = 0; i < Math.min(lines.length, 20); i++) {
            if (kept.length() > 0) {
                kept.append('\n');
            }
            kept.append(lines[i]);
        }
        HihigramPrefs.setString("HihigramLinkCleanerRecent", kept.toString());
    }

    public static String recentLog() {
        return HihigramPrefs.getString("HihigramLinkCleanerRecent", "");
    }
}
