package org.telegram.messenger.hihigram;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Credentials;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import tw.nekomimi.nekogram.helpers.SettingsBackupHelper;
import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.utils.GsonUtil;

/**
 * Sync &amp; Backup Hub (new idea 6): reversible settings history, encrypted
 * portable backups, WebDAV/self-host upload/download, QR pairing and read-state
 * export/import. Telegram cloud sync still uses the existing CloudSettingsHelper.
 */
public final class HihigramSyncBackup {
    public static final String PROVIDER_CLOUD = "telegram_cloud";
    public static final String PROVIDER_WEBDAV = "webdav";
    public static final String PROVIDER_SELFHOST = "selfhost";
    private static final String ENVELOPE_FORMAT = "hihigram-backup-envelope-v1";
    private static final int MAX_VERSIONS = 8;

    private HihigramSyncBackup() {
    }

    public static String provider() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_PROVIDER, PROVIDER_CLOUD);
        if (PROVIDER_WEBDAV.equals(value) || PROVIDER_SELFHOST.equals(value)) {
            return value;
        }
        return PROVIDER_CLOUD;
    }

    public static boolean encryptionEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYNC_HUB_ENCRYPT, false)
                || HihigramPrefs.getBool(HihigramFeatureKeys.BACKUP_HUB_ENCRYPT, false);
    }

    public static String passphrase() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.BACKUP_HUB_PASSPHRASE, "");
        if (TextUtils.isEmpty(value)) {
            value = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_TOKEN, "");
        }
        return value;
    }

    // ------------------------------------------------------------------
    // Snapshots and version history
    // ------------------------------------------------------------------

    /** Captures the current settings and prepends a version to the local history. */
    public static String createSnapshot(String source) {
        try {
            String json = SettingsBackupHelper.backupSettingsJson(false, 0, true);
            String payload = encodePayload(json);
            HihigramPrefs.setString(HihigramFeatureKeys.BACKUP_HUB_SETTINGS_SNAPSHOT, payload);
            long now = System.currentTimeMillis();
            HihigramPrefs.setLong(HihigramFeatureKeys.SYNC_HUB_LAST_AT, now);
            HihigramPrefs.setLong(HihigramFeatureKeys.BACKUP_HUB_LAST_AT, now);
            if (HihigramPrefs.getBool(HihigramFeatureKeys.SYNC_HUB_VERSIONING, true)) {
                appendVersion(source == null ? "manual" : source, payload, now);
            }
            return payload;
        } catch (Exception e) {
            FileLog.e("HihigramSyncBackup snapshot failed", e);
            return "";
        }
    }

    private static void appendVersion(String source, String payload, long at) {
        try {
            JSONArray versions = new JSONArray(
                    HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_VERSIONS, "[]"));
            JSONObject entry = new JSONObject();
            entry.put("at", at);
            entry.put("source", source);
            entry.put("payload", payload);
            JSONArray updated = new JSONArray();
            updated.put(entry);
            for (int i = 0; i < versions.length() && updated.length() < MAX_VERSIONS; i++) {
                updated.put(versions.get(i));
            }
            HihigramPrefs.setString(HihigramFeatureKeys.SYNC_HUB_VERSIONS, updated.toString());
        } catch (Exception e) {
            FileLog.e("HihigramSyncBackup version append failed", e);
        }
    }

    public static JSONArray versions() {
        try {
            return new JSONArray(HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_VERSIONS, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static boolean restoreVersion(int index) {
        try {
            JSONArray versions = versions();
            JSONObject entry = versions.optJSONObject(index);
            if (entry == null) {
                return false;
            }
            return restorePayload(entry.optString("payload", ""));
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean restoreLatestSnapshot() {
        return restorePayload(HihigramPrefs.getString(HihigramFeatureKeys.BACKUP_HUB_SETTINGS_SNAPSHOT, ""));
    }

    public static boolean restorePayload(String payload) {
        try {
            String json = decodePayload(payload);
            if (TextUtils.isEmpty(json)) {
                return false;
            }
            SettingsBackupHelper.importSettings(GsonUtil.toJsonObject(json));
            return true;
        } catch (Exception e) {
            FileLog.e("HihigramSyncBackup restore failed", e);
            return false;
        }
    }

    public static String encodePayload(String json) {
        if (!encryptionEnabled()) {
            return json;
        }
        String pass = passphrase();
        if (TextUtils.isEmpty(pass)) {
            return json;
        }
        String encrypted = HihigramVault.encryptPortable(json, pass);
        if (TextUtils.isEmpty(encrypted)) {
            return "";
        }
        try {
            JSONObject envelope = new JSONObject();
            envelope.put("format", ENVELOPE_FORMAT);
            envelope.put("encrypted", true);
            envelope.put("payload", encrypted);
            return envelope.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String decodePayload(String payload) {
        if (TextUtils.isEmpty(payload)) {
            return "";
        }
        String trimmed = payload.trim();
        if (!trimmed.startsWith("{")) {
            return trimmed;
        }
        try {
            JSONObject object = new JSONObject(trimmed);
            if (!ENVELOPE_FORMAT.equals(object.optString("format"))) {
                return trimmed;
            }
            if (!object.optBoolean("encrypted", false)) {
                return object.optString("payload", "");
            }
            String pass = passphrase();
            if (TextUtils.isEmpty(pass)) {
                return "";
            }
            return HihigramVault.decryptPortable(object.optString("payload", ""), pass);
        } catch (Exception e) {
            return "";
        }
    }

    // ------------------------------------------------------------------
    // Remote transports
    // ------------------------------------------------------------------

    private static OkHttpClient client() {
        return new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .build();
    }

    private static String joinUrl(String base, String path) {
        if (TextUtils.isEmpty(base)) {
            return "";
        }
        String trimmed = base.trim();
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (path == null || path.isEmpty()) {
            return trimmed;
        }
        return trimmed + (path.startsWith("/") ? path : "/" + path);
    }

    /** Blocking upload for use on a background thread. Returns null on success. */
    public static String upload(String payload, String filename) {
        if (TextUtils.isEmpty(payload)) {
            return "empty payload";
        }
        String provider = provider();
        try {
            if (PROVIDER_WEBDAV.equals(provider)) {
                String base = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_URL, "");
                String user = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_USER, "");
                String pass = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_PASS, "");
                if (TextUtils.isEmpty(base)) {
                    return "WebDAV URL is empty";
                }
                String name = TextUtils.isEmpty(filename) ? "hihigram-settings.json" : filename;
                String url = joinUrl(base, name);
                Request.Builder builder = new Request.Builder().url(url)
                        .put(RequestBody.create(payload, MediaType.get("application/json")));
                if (!TextUtils.isEmpty(user)) {
                    builder.header("Authorization", Credentials.basic(user, pass == null ? "" : pass));
                }
                try (Response response = client().newCall(builder.build()).execute()) {
                    if (!response.isSuccessful()) {
                        return "HTTP " + response.code();
                    }
                    return null;
                }
            }
            if (PROVIDER_SELFHOST.equals(provider)) {
                String base = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_SELFHOST_URL, "");
                String token = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_TOKEN, "");
                if (TextUtils.isEmpty(base)) {
                    return "Self-host URL is empty";
                }
                JSONObject body = new JSONObject();
                body.put("filename", TextUtils.isEmpty(filename) ? "hihigram-settings.json" : filename);
                body.put("payload", payload);
                Request.Builder builder = new Request.Builder()
                        .url(joinUrl(base, "/backup"))
                        .post(RequestBody.create(body.toString(), MediaType.get("application/json")));
                if (!TextUtils.isEmpty(token)) {
                    builder.header("Authorization", "Bearer " + token);
                }
                try (Response response = client().newCall(builder.build()).execute()) {
                    if (!response.isSuccessful()) {
                        return "HTTP " + response.code();
                    }
                    return null;
                }
            }
            return "Use Telegram cloud dialog for " + PROVIDER_CLOUD;
        } catch (Throwable t) {
            return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        }
    }

    /** Blocking download for use on a background thread. Returns null on success. */
    public static String download(String filename) {
        String provider = provider();
        try {
            if (PROVIDER_WEBDAV.equals(provider)) {
                String base = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_URL, "");
                String user = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_USER, "");
                String pass = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_PASS, "");
                if (TextUtils.isEmpty(base)) {
                    return "WebDAV URL is empty";
                }
                String name = TextUtils.isEmpty(filename) ? "hihigram-settings.json" : filename;
                Request.Builder builder = new Request.Builder().url(joinUrl(base, name)).get();
                if (!TextUtils.isEmpty(user)) {
                    builder.header("Authorization", Credentials.basic(user, pass == null ? "" : pass));
                }
                try (Response response = client().newCall(builder.build()).execute()) {
                    if (!response.isSuccessful() || response.body() == null) {
                        return "HTTP " + response.code();
                    }
                    lastDownloaded = response.body().string();
                    return null;
                }
            }
            if (PROVIDER_SELFHOST.equals(provider)) {
                String base = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_SELFHOST_URL, "");
                String token = HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_TOKEN, "");
                if (TextUtils.isEmpty(base)) {
                    return "Self-host URL is empty";
                }
                String query = TextUtils.isEmpty(filename) ? "/latest"
                        : "/backup?name=" + Uri.encode(filename);
                Request.Builder builder = new Request.Builder().url(joinUrl(base, query)).get();
                if (!TextUtils.isEmpty(token)) {
                    builder.header("Authorization", "Bearer " + token);
                }
                try (Response response = client().newCall(builder.build()).execute()) {
                    if (!response.isSuccessful() || response.body() == null) {
                        return "HTTP " + response.code();
                    }
                    lastDownloaded = response.body().string();
                    return null;
                }
            }
            return "Use Telegram cloud dialog for " + PROVIDER_CLOUD;
        } catch (Throwable t) {
            return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        }
    }

    private static volatile String lastDownloaded = "";

    public static String getLastDownloaded() {
        return lastDownloaded;
    }

    // ------------------------------------------------------------------
    // QR pairing
    // ------------------------------------------------------------------

    public static String buildPairingUri() {
        Uri.Builder builder = Uri.parse("hihigram://sync/pair").buildUpon();
        builder.appendQueryParameter("provider", provider());
        builder.appendQueryParameter("url", HihigramPrefs.getString(
                PROVIDER_WEBDAV.equals(provider())
                        ? HihigramFeatureKeys.SYNC_HUB_WEBDAV_URL
                        : HihigramFeatureKeys.SYNC_HUB_SELFHOST_URL, ""));
        builder.appendQueryParameter("user", HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_USER, ""));
        builder.appendQueryParameter("token", HihigramPrefs.getString(HihigramFeatureKeys.SYNC_HUB_TOKEN, ""));
        return builder.build().toString();
    }

    public static boolean importPairingUri(String raw) {
        if (TextUtils.isEmpty(raw)) {
            return false;
        }
        try {
            Uri uri = Uri.parse(raw.trim());
            if (!"hihigram".equals(uri.getScheme()) || !"sync".equals(uri.getHost())) {
                return false;
            }
            String provider = uri.getQueryParameter("provider");
            if (!PROVIDER_WEBDAV.equals(provider) && !PROVIDER_SELFHOST.equals(provider)) {
                return false;
            }
            HihigramPrefs.setString(HihigramFeatureKeys.SYNC_HUB_PROVIDER, provider);
            String url = uri.getQueryParameter("url");
            String user = uri.getQueryParameter("user");
            String token = uri.getQueryParameter("token");
            if (PROVIDER_WEBDAV.equals(provider)) {
                HihigramPrefs.setString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_URL, url == null ? "" : url);
                HihigramPrefs.setString(HihigramFeatureKeys.SYNC_HUB_WEBDAV_USER, user == null ? "" : user);
            } else {
                HihigramPrefs.setString(HihigramFeatureKeys.SYNC_HUB_SELFHOST_URL, url == null ? "" : url);
                HihigramPrefs.setString(HihigramFeatureKeys.SYNC_HUB_TOKEN, token == null ? "" : token);
            }
            HihigramPrefs.setString(HihigramFeatureKeys.SYNC_HUB_QR_PAIRING, raw.trim());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Read state export/import
    // ------------------------------------------------------------------

    public static String exportReadState(int account) {
        try {
            JSONArray array = new JSONArray();
            List<TLRPC.Dialog> dialogs = org.telegram.messenger.MessagesController
                    .getInstance(account).getDialogs(0);
            int count = 0;
            for (TLRPC.Dialog dialog : dialogs) {
                if (dialog == null) {
                    continue;
                }
                JSONObject object = new JSONObject();
                object.put("id", dialog.id);
                object.put("inbox", dialog.read_inbox_max_id);
                object.put("outbox", dialog.read_outbox_max_id);
                object.put("top", dialog.top_message);
                object.put("unread", dialog.unread_count);
                array.put(object);
                if (++count >= 1000) {
                    break;
                }
            }
            JSONObject result = new JSONObject();
            result.put("account", account);
            result.put("createdAt", System.currentTimeMillis());
            result.put("dialogs", array);
            return result.toString();
        } catch (Throwable t) {
            FileLog.e("HihigramSyncBackup exportReadState failed", t);
            return "";
        }
    }

    /** Applies read positions locally by marking dialogs read up to the exported inbox id. */
    public static int importReadState(int account, String raw) {
        if (TextUtils.isEmpty(raw)) {
            return 0;
        }
        try {
            JSONObject root = new JSONObject(raw.trim());
            JSONArray array = root.optJSONArray("dialogs");
            if (array == null) {
                return 0;
            }
            int applied = 0;
            org.telegram.messenger.MessagesController controller =
                    org.telegram.messenger.MessagesController.getInstance(account);
            for (int i = 0; i < array.length() && i < 1000; i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                long dialogId = object.optLong("id", 0);
                int inbox = object.optInt("inbox", 0);
                if (dialogId == 0 || inbox <= 0) {
                    continue;
                }
                try {
                    controller.markDialogAsRead(dialogId, inbox, 0, 0, false, 0, 0, false, 0);
                    applied++;
                } catch (Throwable ignored) {
                }
            }
            return applied;
        } catch (Throwable t) {
            FileLog.e("HihigramSyncBackup importReadState failed", t);
            return 0;
        }
    }

    private static final class lastDownloadedHolder {
    }
}
