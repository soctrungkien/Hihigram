/*
 * Badge support for Hihigram, based on the badge idea from exteraGram.
 *
 * This is the source code of exteraGram for Android.
 * We do not and cannot prevent the use of our code,
 * but be respectful and credit the original author.
 *
 * Copyright @exteraGram, 2022-2026
 *
 * Licensed under the GNU GPL v. 3 or later, with the additional terms
 * in ADDITIONAL_TERMS.md at the root of the repository.
 */

package com.exteragram.messenger.badges;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;

import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;

import com.exteragram.messenger.utils.network.ExteraHttpClient;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import org.json.JSONObject;

/**
 * Fetches badge state from the Hihigram badge service and caches it per user id.
 * The setting {@code ApiBadge} controls whether badges are shown at all.
 */
public final class ApiBadgeController {

    public static final ApiBadgeController INSTANCE = new ApiBadgeController();

    private static final String ENDPOINT = "https://project-33dtd.vercel.app/api/tg-badge?check=";
    private static final String PREFS_NAME = "hihigram_api_badge";
    private static final String PREFS_KEY_PREFIX = "badge_";
    /** This account is always shown as a verified Hihigram badge holder. */
    public static final long ALWAYS_BADGE_USER_ID = 6304803959L;

    private final ConcurrentHashMap<Long, Boolean> cache = new ConcurrentHashMap<>();
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();
    /** Ids already answered by the service during this process, so the UI does not re-request on every bind. */
    private final Set<Long> fetched = ConcurrentHashMap.newKeySet();

    private ApiBadgeController() {
    }

    /** Hihigram badges are always on; the old ApiBadge toggle was removed. */
    public boolean isEnabled() {
        return true;
    }

    private static SharedPreferences prefs() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) {
            return null;
        }
        try {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    /** Returns the cached badge state. Never performs network work on the caller thread. */
    public boolean hasBadge(long userId) {
        if (!isEnabled() || userId <= 0) {
            return false;
        }
        if (userId == ALWAYS_BADGE_USER_ID) {
            return true;
        }
        Boolean cached = cache.get(userId);
        if (cached != null) {
            return cached;
        }
        SharedPreferences p = prefs();
        if (p != null) {
            try {
                if (p.contains(PREFS_KEY_PREFIX + userId)) {
                    boolean has = p.getBoolean(PREFS_KEY_PREFIX + userId, false);
                    cache.put(userId, has);
                    return has;
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
        return false;
    }

    /** Starts an asynchronous check if this user has not been checked yet. */
    public void check(long userId) {
        if (!isEnabled() || userId <= 0 || fetched.contains(userId) || !inFlight.add(userId)) {
            return;
        }
        Request request = new Request.Builder()
                .url(ENDPOINT + userId)
                .get()
                .build();
        ExteraHttpClient.INSTANCE.getClient().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                inFlight.remove(userId);
                FileLog.e(e);
            }

            @Override
            public void onResponse(Call call, Response response) {
                inFlight.remove(userId);
                boolean has = false;
                try {
                    if (response.isSuccessful()) {
                        ResponseBody body = response.body();
                        if (body != null) {
                            JSONObject json = new JSONObject(body.string());
                            has = json.optBoolean("ok", false) && json.optBoolean("has", false);
                        }
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                } finally {
                    response.close();
                }
                cache.put(userId, has);
                fetched.add(userId);
                SharedPreferences p = prefs();
                if (p != null) {
                    try {
                        p.edit().putBoolean(PREFS_KEY_PREFIX + userId, has).apply();
                    } catch (Throwable e) {
                        FileLog.e(e);
                    }
                }
                refreshUi();
            }
        });
    }

    private static void refreshUi() {
        AndroidUtilities.runOnUIThread(() -> {
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (UserConfig.getInstance(account).isClientActivated()) {
                    NotificationCenter.getInstance(account).postNotificationName(
                            NotificationCenter.updateInterfaces,
                            MessagesController.UPDATE_MASK_EMOJI_STATUS);
                }
            }
        });
    }

    /** Called when the badge setting is toggled: drop cached answers and refresh every visible title. */
    public void onSettingChanged() {
        clearCache();
        if (isEnabled()) {
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (UserConfig.getInstance(account).isClientActivated()) {
                    TLRPC.User self = UserConfig.getInstance(account).getCurrentUser();
                    if (self != null) {
                        check(self.id);
                    }
                }
            }
        }
        refreshUi();
    }

    /** Invalidates cached state, e.g. when the setting is toggled. */
    public void clearCache() {
        cache.clear();
        fetched.clear();
        inFlight.clear();
        SharedPreferences p = prefs();
        if (p != null) {
            try {
                p.edit().clear().apply();
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
    }

    /**
     * Returns a badge drawable when the user has a badge. The first call only starts the
     * asynchronous check; a subsequent UI refresh will show the badge once the result arrives.
     */
    public Drawable getBadgeDrawable(long userId) {
        if (!isEnabled() || userId <= 0) {
            return null;
        }
        check(userId);
        if (!hasBadge(userId)) {
            return null;
        }
        // Verified ("tg-badge") users use a small circular Hihigram launcher icon.
        android.content.Context context = ApplicationLoader.applicationContext;
        if (context == null) {
            return null;
        }
        android.graphics.Bitmap bitmap = BitmapFactory.decodeResource(context.getResources(), R.mipmap.ic_launcher_hihigram_round);
        if (bitmap == null) {
            return null;
        }
        int size = AndroidUtilities.dp(14);
        // Scale first so the drawable's intrinsic size matches what SimpleTextView draws.
        bitmap = android.graphics.Bitmap.createScaledBitmap(bitmap, size, size, true);
        androidx.core.graphics.drawable.RoundedBitmapDrawable drawable = RoundedBitmapDrawableFactory.create(context.getResources(), bitmap);
        drawable.setCircular(true);
        drawable.setBounds(0, 0, size, size);
        return drawable;
    }
}
