/*
 * Read-only exteraGram badge integration; schemas/routes from exteraSquad/exteraGram.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.exteragram.messenger.badges;

import android.content.Context;
import android.content.SharedPreferences;

import com.exteragram.messenger.api.dto.BadgeDTO;
import com.exteragram.messenger.utils.network.ExteraHttpClient;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Kept separate from Hihigram's existing ApiBadgeController and its service/setting. */
final class ExteraProfileBadgeSource {
    // ApiClient.kt + ApiService.kt: GET /profiles/{userId}, ProfileDTO + BadgeDTO.
    private static final String ENDPOINT = "https://api.exteragram.app/api/v1/profiles/";
    private static final long REFRESH_MS = 60 * 60 * 1000L;
    private static final long CACHE_MS = 24 * 60 * 60 * 1000L;
    private static final long RETRY_MS = 5 * 60 * 1000L;
    private static final int MAX_RESPONSE_BYTES = 16 * 1024;
    private static final int MAX_ENTRIES = 512;
    private static final int MAX_IN_FLIGHT = 4;
    // Cache, disk-load admission, retry timestamps and pending work share one bounded LRU.
    // A busy entry is not evicted; there are at most MAX_IN_FLIGHT such entries.
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);
    private final DispatchQueue queue = new DispatchQueue("exteraProfileBadges");
    private int activeRequests;
    private boolean diskPruned;

    private static final class Entry {
        final long id;
        final boolean user;
        final String key;
        Profile profile;
        long attemptedAt;
        boolean loaded;
        boolean pending;
        boolean inFlight;

        Entry(long id, boolean user, String key) {
            this.id = id;
            this.user = user;
            this.key = key;
        }
    }

    static final class Profile {
        final BadgeDTO badge;
        final String status;
        final boolean canChange;
        final Integer number;
        final long fetchedAt;

        Profile(JSONObject json, long fetchedAt) throws Exception {
            boolean deleted = json.optBoolean("deleted", false);
            status = deleted ? "DEFAULT" : json.getString("status");
            if (!"DEFAULT".equals(status) && !"SUPPORTER".equals(status) && !"DEVELOPER".equals(status)) {
                throw new IOException("Unknown profile status");
            }
            JSONObject custom = deleted ? null : json.optJSONObject("badge");
            long document = custom != null ? custom.getLong("documentId") : 0;
            String text = custom != null && !custom.isNull("text") ? custom.optString("text") : null;
            badge = !deleted && document > 0
                    ? new BadgeDTO(document, text != null ? text.substring(0, Math.min(text.length(), 1024)) : null) : null;
            canChange = !deleted && (json.optBoolean("canChangeBadge", false) || "DEVELOPER".equals(status));
            number = !deleted && !json.isNull("number") && json.optInt("number", -1) >= 0
                    ? json.getInt("number") : null;
            this.fetchedAt = fetchedAt;
        }
    }

    private SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("hihigram_extera_profile_badges", Context.MODE_PRIVATE);
    }

    Profile get(long id, boolean user) {
        if (id <= 0 || !ApiBadgeController.INSTANCE.isEnabled()) return null;
        String key = (user ? "USER_" : "CHAT_") + id;
        synchronized (entries) {
            Entry entry = entries.get(key);
            if (entry == null) {
                if (entries.size() >= MAX_ENTRIES) {
                    Iterator<Entry> iterator = entries.values().iterator();
                    while (iterator.hasNext()) {
                        if (!iterator.next().inFlight) {
                            iterator.remove();
                            break;
                        }
                    }
                }
                entry = new Entry(id, user, key);
                entries.put(key, entry);
                Entry loading = entry;
                queue.postRunnable(() -> load(loading));
            } else if (entry.loaded && !entry.inFlight && needsRefresh(entry, System.currentTimeMillis())) {
                // Also resume a pending lookup after the badge setting is re-enabled.
                entry.pending = true;
                queue.postRunnable(this::pumpRequests);
            }
            Profile profile = entry.profile;
            if (profile != null && !fresh(profile.fetchedAt, System.currentTimeMillis(), CACHE_MS)) {
                entry.profile = null;
                profile = null;
            }
            return profile;
        }
    }

    private static boolean fresh(long time, long now, long lifetime) {
        return time > 0 && now >= time && now - time < lifetime;
    }

    private static boolean needsRefresh(Entry entry, long now) {
        return (entry.profile == null || !fresh(entry.profile.fetchedAt, now, REFRESH_MS))
                && !fresh(entry.attemptedAt, now, RETRY_MS);
    }

    private void load(Entry entry) {
        Profile savedProfile = null;
        try {
            SharedPreferences preferences = prefs();
            if (!diskPruned) {
                pruneDisk(preferences, null);
                diskPruned = true;
            }
            String saved = preferences.getString(entry.key, null);
            if (saved != null) {
                JSONObject envelope = new JSONObject(saved);
                JSONObject json = envelope.getJSONObject("profile");
                long time = envelope.getLong("time");
                if (validIdentity(json, entry.id, entry.user) && fresh(time, System.currentTimeMillis(), CACHE_MS)) {
                    savedProfile = new Profile(json, time);
                } else {
                    preferences.edit().remove(entry.key).apply();
                }
            }
        } catch (Exception ignored) {
            prefs().edit().remove(entry.key).apply();
        }
        synchronized (entries) {
            if (entries.get(entry.key) != entry) return;
            entry.profile = savedProfile;
            entry.loaded = true;
            entry.pending = needsRefresh(entry, System.currentTimeMillis());
        }
        if (savedProfile != null) refreshUi();
        pumpRequests();
    }

    private static boolean validIdentity(JSONObject json, long id, boolean user) {
        return json.optLong("id", 0) == id && (user ? "USER" : "CHAT").equals(json.optString("type"));
    }

    /** Runs on the badge queue. Never send account tokens, sessions, contacts or bulk lists. */
    private void pumpRequests() {
        if (!ApiBadgeController.INSTANCE.isEnabled()) return;
        ArrayList<Entry> requests = new ArrayList<>();
        synchronized (entries) {
            for (Entry entry : entries.values()) {
                if (activeRequests >= MAX_IN_FLIGHT) break;
                if (!entry.pending || entry.inFlight) continue;
                entry.pending = false;
                if (!needsRefresh(entry, System.currentTimeMillis())) continue;
                entry.inFlight = true;
                entry.attemptedAt = System.currentTimeMillis();
                activeRequests++;
                requests.add(entry);
            }
        }
        for (Entry entry : requests) request(entry);
    }

    private void request(Entry entry) {
        Request request = new Request.Builder().url(ENDPOINT + entry.id).get().build();
        ExteraHttpClient.INSTANCE.getClient().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                queue.postRunnable(() -> complete(entry, null));
            }

            @Override
            public void onResponse(Call call, Response response) {
                JSONObject answer = null;
                try (Response result = response) {
                    if (result.code() == 404) {
                        // An authoritative absence revokes stale badge/status/ownership state.
                        answer = new JSONObject().put("id", entry.id).put("type", entry.user ? "USER" : "CHAT")
                                .put("status", "DEFAULT").put("deleted", true);
                    } else {
                        ResponseBody body = result.body();
                        if (result.isSuccessful() && body != null && body.contentLength() <= MAX_RESPONSE_BYTES) {
                            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                            try (InputStream input = body.byteStream()) {
                                byte[] buffer = new byte[2048];
                                int count;
                                while ((count = input.read(buffer)) != -1) {
                                    if (bytes.size() + count > MAX_RESPONSE_BYTES) throw new IOException("Profile response too large");
                                    bytes.write(buffer, 0, count);
                                }
                            }
                            JSONObject json = new JSONObject(bytes.toString("UTF-8"));
                            if (validIdentity(json, entry.id, entry.user)) answer = json;
                        }
                    }
                } catch (Exception ignored) {
                    // Network/schema errors are not a negative badge answer.
                }
                JSONObject json = answer;
                queue.postRunnable(() -> complete(entry, json));
            }
        });
    }

    private void complete(Entry entry, JSONObject json) {
        boolean changed = false;
        try {
            if (json != null && ApiBadgeController.INSTANCE.isEnabled()) {
                long now = System.currentTimeMillis();
                Profile profile = new Profile(json, now);
                synchronized (entries) {
                    if (entries.get(entry.key) == entry) {
                        entry.profile = profile;
                        changed = true;
                    }
                }
                if (changed) {
                    SharedPreferences preferences = prefs();
                    pruneDisk(preferences, entry.key);
                    String envelope = new JSONObject().put("time", now).put("profile", json).toString();
                    preferences.edit().putString(entry.key, envelope).apply();
                }
            }
        } catch (Exception ignored) {
            // Keep the last valid answer until its hard expiry; malformed data grants nothing.
        } finally {
            synchronized (entries) {
                entry.inFlight = false;
                activeRequests--;
            }
            if (changed) refreshUi();
            pumpRequests();
        }
    }

    /** Expire corrupt/old records and evict only the oldest, never clear unrelated good cache. */
    private void pruneDisk(SharedPreferences preferences, String incomingKey) {
        Map<String, ?> saved = preferences.getAll();
        ArrayList<Map.Entry<String, Long>> retained = new ArrayList<>();
        SharedPreferences.Editor editor = preferences.edit();
        long now = System.currentTimeMillis();
        for (Map.Entry<String, ?> record : saved.entrySet()) {
            if (record.getKey().equals(incomingKey)) {
                editor.remove(record.getKey());
                continue;
            }
            try {
                JSONObject envelope = new JSONObject((String) record.getValue());
                long time = envelope.getLong("time");
                if (!fresh(time, now, CACHE_MS)) throw new IOException("Expired badge cache");
                retained.add(new java.util.AbstractMap.SimpleEntry<>(record.getKey(), time));
            } catch (Exception ignored) {
                editor.remove(record.getKey());
            }
        }
        retained.sort((first, second) -> Long.compare(first.getValue(), second.getValue()));
        int maximum = incomingKey != null ? MAX_ENTRIES - 1 : MAX_ENTRIES;
        for (int i = 0; i < retained.size() - maximum; i++) editor.remove(retained.get(i).getKey());
        editor.apply();
    }

    private static void refreshUi() {
        AndroidUtilities.runOnUIThread(() -> {
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (UserConfig.getInstance(account).isClientActivated()) {
                    NotificationCenter.getInstance(account).postNotificationName(
                            NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_EMOJI_STATUS);
                }
            }
        });
    }
}
