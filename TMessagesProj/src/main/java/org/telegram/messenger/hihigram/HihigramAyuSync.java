package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.json.JSONObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;

import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-6 AyuSync-inspired read-state sync, WAL preference and drawer kill button.
 * The optional endpoint receives {account, dialogs} JSON for a device-to-device
 * exchange; it is disabled by default and never runs automatically offline.
 */
public final class HihigramAyuSync {
    public static final String WAL_NORMAL = "normal";
    public static final String WAL_WAL = "wal";
    public static final String WAL_TRUNCATE = "truncate";

    private HihigramAyuSync() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AYU_SYNC_ENABLED, false);
    }

    public static boolean readStateSync() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AYU_SYNC_READ_STATE, false);
    }

    public static boolean walEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AYU_SYNC_WAL, true);
    }

    public static String walMode() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.AYU_SYNC_WAL_MODE, WAL_WAL);
        if (WAL_TRUNCATE.equals(value) || WAL_NORMAL.equals(value)) {
            return value;
        }
        return WAL_WAL;
    }

    public static boolean killButton() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AYU_SYNC_KILL_BUTTON, false);
    }

    public static boolean killConfirm() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AYU_SYNC_KILL_CONFIRM, true);
    }

    public static String endpoint() {
        return HihigramPrefs.getString(HihigramFeatureKeys.AYU_SYNC_ENDPOINT, "").trim();
    }

    public static String token() {
        return HihigramPrefs.getString(HihigramFeatureKeys.AYU_SYNC_TOKEN, "").trim();
    }

    /** Manual push of the current read-state snapshot. Blocking; call off UI thread. */
    public static String pushReadState(int account) {
        if (!isEnabled() || !readStateSync()) {
            return "AyuSync read-state is disabled";
        }
        String base = endpoint();
        if (TextUtils.isEmpty(base)) {
            return "Endpoint is empty";
        }
        try {
            String state = HihigramSyncBackup.exportReadState(account);
            if (TextUtils.isEmpty(state)) {
                return "No read state";
            }
            JSONObject body = new JSONObject();
            body.put("account", account);
            body.put("owner", UserConfig.getInstance(account).getClientUserId());
            body.put("readState", new JSONObject(state));
            Request.Builder builder = new Request.Builder()
                    .url(base.endsWith("/") ? base + "read-state" : base + "/read-state")
                    .post(RequestBody.create(body.toString(), MediaType.get("application/json")));
            String token = token();
            if (!TextUtils.isEmpty(token)) {
                builder.header("Authorization", "Bearer " + token);
            }
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build();
            try (Response response = client.newCall(builder.build()).execute()) {
                if (!response.isSuccessful()) {
                    return "HTTP " + response.code();
                }
                long now = System.currentTimeMillis();
                HihigramPrefs.setLong(HihigramFeatureKeys.AYU_SYNC_LAST_SYNC, now);
                HihigramPrefs.setString(HihigramFeatureKeys.AYU_SYNC_LAST_STATE, "pushed");
                return null;
            }
        } catch (Throwable t) {
            FileLog.e("HihigramAyuSync push failed", t);
            return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        }
    }

    /** Manual pull and apply of read state. Blocking; call off UI thread. */
    public static String pullReadState(int account) {
        if (!isEnabled() || !readStateSync()) {
            return "AyuSync read-state is disabled";
        }
        String base = endpoint();
        if (TextUtils.isEmpty(base)) {
            return "Endpoint is empty";
        }
        try {
            Request.Builder builder = new Request.Builder()
                    .url(base.endsWith("/") ? base + "read-state" : base + "/read-state")
                    .get();
            String token = token();
            if (!TextUtils.isEmpty(token)) {
                builder.header("Authorization", "Bearer " + token);
            }
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build();
            try (Response response = client.newCall(builder.build()).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return "HTTP " + response.code();
                }
                String raw = response.body().string();
                JSONObject root = new JSONObject(raw);
                JSONObject readState = root.optJSONObject("readState");
                int applied = HihigramSyncBackup.importReadState(account,
                        readState == null ? raw : readState.toString());
                long now = System.currentTimeMillis();
                HihigramPrefs.setLong(HihigramFeatureKeys.AYU_SYNC_LAST_SYNC, now);
                HihigramPrefs.setString(HihigramFeatureKeys.AYU_SYNC_LAST_STATE, "pulled:" + applied);
                return null;
            }
        } catch (Throwable t) {
            FileLog.e("HihigramAyuSync pull failed", t);
            return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        }
    }

    public static String status() {
        long last = HihigramPrefs.getLong(HihigramFeatureKeys.AYU_SYNC_LAST_SYNC, 0);
        String state = HihigramPrefs.getString(HihigramFeatureKeys.AYU_SYNC_LAST_STATE, "");
        if (last == 0) {
            return "never";
        }
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                .format(new java.util.Date(last)) + " " + state;
    }
}
