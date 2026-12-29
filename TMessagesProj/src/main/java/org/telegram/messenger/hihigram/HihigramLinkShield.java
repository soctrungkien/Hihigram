package org.telegram.messenger.hihigram;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Link &amp; Network Shield (new idea 7): extends the P0-4 cleaner with short
 * link resolution, allowlist, strict logging and an optional proxy/VPN guard.
 */
public final class HihigramLinkShield {
    public interface ResolveCallback {
        void onResolved(String finalUrl, String error);
    }

    private static final Set<String> SHORT_HOSTS = new HashSet<>(Arrays.asList(
            "bit.ly", "t.co", "tinyurl.com", "goo.gl", "ow.ly", "is.gd", "buff.ly",
            "shorturl.at", "s.id", "cutt.ly", "rebrand.ly", "rb.gy", "tiny.cc",
            "t.ly", "v.gd", "bl.ink", "snip.ly", "shorte.st", "adf.ly", "ouo.io"));

    private HihigramLinkShield() {
    }

    public static boolean proxyGuard() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LINK_SHIELD_PROXY_GUARD, false);
    }

    public static boolean vpnGuard() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LINK_SHIELD_VPN_GUARD, false);
    }

    public static boolean logUi() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LINK_SHIELD_LOG_UI, true);
    }

    public static boolean strict() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LINK_SHIELD_STRICT, false);
    }

    public static Set<String> allowlist() {
        return new HashSet<>(HihigramPrefs.getCsvSet(HihigramFeatureKeys.LINK_SHIELD_ALLOWLIST));
    }

    public static boolean isShortHost(String host) {
        if (TextUtils.isEmpty(host)) {
            return false;
        }
        String lower = host.toLowerCase(Locale.ROOT);
        for (String shortHost : SHORT_HOSTS) {
            if (lower.equals(shortHost) || lower.endsWith("." + shortHost)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAllowlisted(String host) {
        if (TextUtils.isEmpty(host)) {
            return false;
        }
        String lower = host.toLowerCase(Locale.ROOT);
        for (String entry : allowlist()) {
            String value = entry.toLowerCase(Locale.ROOT);
            if (!value.isEmpty() && (lower.equals(value) || lower.endsWith("." + value))) {
                return true;
            }
        }
        return false;
    }

    /** Returns true when the current network satisfies the configured guard. */
    public static boolean isNetworkAllowed(Context context) {
        if (!proxyGuard() && !vpnGuard()) {
            return true;
        }
        boolean proxy = org.telegram.messenger.SharedConfig.isProxyEnabled();
        boolean vpn = false;
        ConnectivityManager cm = context == null ? null
                : (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            try {
                Network active = cm.getActiveNetwork();
                NetworkCapabilities caps = active == null ? null : cm.getNetworkCapabilities(active);
                vpn = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
            } catch (Throwable ignored) {
            }
        }
        if (proxyGuard() && vpnGuard()) {
            return proxy || vpn;
        }
        if (proxyGuard()) {
            return proxy;
        }
        return vpn;
    }

    /**
     * Cleans a URL and optionally resolves known short links before calling back.
     * Callback runs on the calling thread; use Utilities.globalQueue for network work.
     */
    public static void process(String url, ResolveCallback callback) {
        if (TextUtils.isEmpty(url)) {
            callback.onResolved(url, null);
            return;
        }
        String cleaned;
        try {
            cleaned = HihigramLinkCleaner.cleanForOpen(url);
        } catch (Throwable t) {
            cleaned = url;
        }
        if (cleaned == null) {
            log("blocked " + url);
            callback.onResolved(null, "blocked");
            return;
        }
        android.net.Uri uri = android.net.Uri.parse(cleaned);
        String host = uri.getHost();
        if (isAllowlisted(host)) {
            callback.onResolved(cleaned, null);
            return;
        }
        if (HihigramLinkCleaner.resolveShortLinks() && isShortHost(host)) {
            String resolved = resolveShortUrlBlocking(cleaned);
            if (!TextUtils.isEmpty(resolved) && !resolved.equals(cleaned)) {
                String finalUrl = HihigramLinkCleaner.cleanForOpen(resolved);
                String finalValue = finalUrl == null ? resolved : finalUrl;
                HihigramPrefs.setString(HihigramFeatureKeys.LINK_SHIELD_LAST_RESOLVED, finalValue);
                log("resolved " + cleaned + " -> " + finalValue);
                callback.onResolved(finalValue, null);
                return;
            }
        }
        callback.onResolved(cleaned, null);
    }

    /** Follows redirects manually, bounded to 6 hops. */
    public static String resolveShortUrlBlocking(String url) {
        if (TextUtils.isEmpty(url)) {
            return url;
        }
        OkHttpClient client = new OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build();
        String current = url;
        try {
            for (int hop = 0; hop < 6; hop++) {
                Request request = new Request.Builder()
                        .url(current)
                        .head()
                        .header("User-Agent", "Mozilla/5.0 (Android) HihigramLinkShield")
                        .build();
                try (Response response = client.newCall(request).execute()) {
                    String location = response.header("Location");
                    if (location == null || location.isEmpty()) {
                        // Some shorteners only redirect on GET.
                        Request get = new Request.Builder().url(current).get()
                                .header("User-Agent", "Mozilla/5.0 (Android) HihigramLinkShield").build();
                        try (Response getResponse = client.newCall(get).execute()) {
                            location = getResponse.header("Location");
                        } catch (Throwable ignored) {
                        }
                    }
                    if (location == null || location.isEmpty()) {
                        return current;
                    }
                    String next = okhttp3.HttpUrl.parse(current).resolve(location) != null
                            ? okhttp3.HttpUrl.parse(current).resolve(location).toString() : location;
                    if (next.equals(current)) {
                        return current;
                    }
                    current = next;
                    if (!isShortHost(okhttp3.HttpUrl.parse(current) == null ? null : okhttp3.HttpUrl.parse(current).host())) {
                        break;
                    }
                }
            }
        } catch (Throwable t) {
            FileLogSafe.log("HihigramLinkShield resolve failed", t);
        }
        return current;
    }

    public static void log(String message) {
        if (TextUtils.isEmpty(message)) {
            return;
        }
        if (logUi()) {
            HihigramLinkCleaner.log(message);
        } else {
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
    }

    public static String exportRules() {
        try {
            JSONObject object = new JSONObject();
            object.put("enabled", HihigramLinkCleaner.isEnabled());
            object.put("cleanOnOpen", HihigramLinkCleaner.cleanOnOpen());
            object.put("cleanOnPaste", HihigramLinkCleaner.cleanOnPaste());
            object.put("resolveShort", HihigramLinkCleaner.resolveShortLinks());
            object.put("blockAds", HihigramLinkCleaner.blockAds());
            object.put("proxyGuard", proxyGuard());
            object.put("vpnGuard", vpnGuard());
            object.put("strict", strict());
            object.put("allowlist", HihigramPrefs.getString(HihigramFeatureKeys.LINK_SHIELD_ALLOWLIST, ""));
            return object.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static boolean importRules(String raw) {
        if (TextUtils.isEmpty(raw)) {
            return false;
        }
        try {
            JSONObject object = new JSONObject(raw.trim());
            HihigramPrefs.setBool(HihigramFeatureKeys.LINK_CLEANER_ENABLED, object.optBoolean("enabled", false));
            HihigramPrefs.setBool(HihigramFeatureKeys.LINK_CLEANER_ON_OPEN, object.optBoolean("cleanOnOpen", true));
            HihigramPrefs.setBool(HihigramFeatureKeys.LINK_CLEANER_ON_PASTE, object.optBoolean("cleanOnPaste", false));
            HihigramPrefs.setBool(HihigramFeatureKeys.LINK_CLEANER_RESOLVE_SHORT, object.optBoolean("resolveShort", false));
            HihigramPrefs.setBool(HihigramFeatureKeys.LINK_CLEANER_BLOCK_ADS, object.optBoolean("blockAds", false));
            HihigramPrefs.setBool(HihigramFeatureKeys.LINK_SHIELD_PROXY_GUARD, object.optBoolean("proxyGuard", false));
            HihigramPrefs.setBool(HihigramFeatureKeys.LINK_SHIELD_VPN_GUARD, object.optBoolean("vpnGuard", false));
            HihigramPrefs.setBool(HihigramFeatureKeys.LINK_SHIELD_STRICT, object.optBoolean("strict", false));
            HihigramPrefs.setString(HihigramFeatureKeys.LINK_SHIELD_ALLOWLIST, object.optString("allowlist", ""));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static final class FileLogSafe {
        static void log(String message, Throwable t) {
            try {
                org.telegram.messenger.FileLog.e(message, t);
            } catch (Throwable ignored) {
            }
        }
    }
}
