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
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;

import com.exteragram.messenger.utils.network.ExteraHttpClient;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import org.json.JSONObject;

/** Fetches badge state from the Hihigram badge service and caches it per user id. */
public final class ApiBadgeController {

    public static final ApiBadgeController INSTANCE = new ApiBadgeController();

    private static final String ENDPOINT = "https://project-33dtd.vercel.app/api/tg-badge?check=";
    private static final String BADGE_IMAGE_URL = "https://raw.githubusercontent.com/soctrungkien/Hihigram/refs/heads/main/badge.png";
    /** Refresh the picture on each visit, but not more often than this. */
    private static final long IMAGE_RETRY_DELAY_MS = 10_000L;
    private static final String PREFS_NAME = "hihigram_api_badge";
    private static final String PREFS_KEY_PREFIX = "badge_";
    private static final String LOG_TAG = "HihigramBadge: ";
    /** This account is always shown as a verified Hihigram badge holder. */
    public static final long ALWAYS_BADGE_USER_ID = 6304803959L;

    /** Do not hammer the service when it is unreachable. */
    private static final long RETRY_DELAY_MS = 30_000L;

    private final ConcurrentHashMap<Long, Boolean> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Long> lastAttempt = new ConcurrentHashMap<>();
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    private volatile boolean imageRefreshing;
    private volatile long lastImageAttempt;
    private volatile Bitmap cachedBadgeBitmap;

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

    /** Starts an asynchronous check; a cached "no" is retried after the throttle. */
    public void check(long userId) {
        if (!isEnabled() || userId <= 0 || !inFlight.add(userId)) {
            return;
        }
        Long previous = lastAttempt.get(userId);
        long now = System.currentTimeMillis();
        if (previous != null && now - previous < RETRY_DELAY_MS) {
            inFlight.remove(userId);
            return;
        }
        lastAttempt.put(userId, now);
        Request request = new Request.Builder().url(ENDPOINT + userId).get().build();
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
                boolean answered = false;
                try {
                    if (response.isSuccessful()) {
                        ResponseBody body = response.body();
                        if (body != null) {
                            JSONObject json = new JSONObject(body.string());
                            has = json.optBoolean("ok", false) && json.optBoolean("has", false);
                            answered = true;
                        }
                    }
                } catch (Exception e) {
                    FileLog.e(e);
                } finally {
                    response.close();
                }
                if (!answered) {
                    return;
                }
                cache.put(userId, has);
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
                            MessagesController.UPDATE_MASK_NAME | MessagesController.UPDATE_MASK_EMOJI_STATUS);
                }
            }
        });
    }

    /** Called when the badge setting is toggled: drop cached answers and refresh every visible title. */
    public void onSettingChanged() {
        clearCache();
        refreshUi();
    }

    public void clearCache() {
        cache.clear();
        inFlight.clear();
        lastAttempt.clear();
        SharedPreferences p = prefs();
        if (p != null) {
            try {
                p.edit().clear().apply();
            } catch (Throwable e) {
                FileLog.e(e);
            }
        }
    }

    private static File badgeCacheFile() {
        Context context = ApplicationLoader.applicationContext;
        return context == null ? null : new File(context.getCacheDir(), "hihigram_badge.png");
    }

    /** Tries to refresh the badge picture; the cached copy is kept when the network fails. */
    private void refreshBadgeImage() {
        long now = System.currentTimeMillis();
        if (imageRefreshing || now - lastImageAttempt < IMAGE_RETRY_DELAY_MS) {
            return;
        }
        imageRefreshing = true;
        lastImageAttempt = now;
        Request request = new Request.Builder().url(BADGE_IMAGE_URL).get().build();
        ExteraHttpClient.INSTANCE.getClient().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                imageRefreshing = false;
                FileLog.d(LOG_TAG + "badge image download failed, using cache");
            }

            @Override
            public void onResponse(Call call, Response response) {
                imageRefreshing = false;
                try {
                    if (!response.isSuccessful()) {
                        return;
                    }
                    ResponseBody body = response.body();
                    if (body == null) {
                        return;
                    }
                    byte[] bytes = body.bytes();
                    File target = badgeCacheFile();
                    if (target == null) {
                        return;
                    }
                    File temp = new File(target.getParentFile(), "hihigram_badge.png.tmp");
                    try (OutputStream out = new FileOutputStream(temp)) {
                        out.write(bytes);
                    }
                    if (!temp.renameTo(target)) {
                        //noinspection ResultOfMethodCallIgnored
                        target.delete();
                        //noinspection ResultOfMethodCallIgnored
                        temp.renameTo(target);
                    }
                    Bitmap decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (decoded != null) {
                        cachedBadgeBitmap = decoded;
                        refreshUi();
                    }
                } catch (Throwable e) {
                    FileLog.e(LOG_TAG + "cannot store badge image", e);
                } finally {
                    response.close();
                }
            }
        });
    }

    /** Returns the downloaded/cached badge picture, or null when nothing is cached yet. */
    private Bitmap loadBadgeBitmap(int size) {
        Bitmap bitmap = cachedBadgeBitmap;
        if (bitmap == null) {
            File file = badgeCacheFile();
            if (file != null && file.exists()) {
                try {
                    bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
                } catch (Throwable e) {
                    bitmap = null;
                }
            }
        }
        if (bitmap == null) {
            return null;
        }
        cachedBadgeBitmap = bitmap;
        if (bitmap.getWidth() == size && bitmap.getHeight() == size) {
            return bitmap;
        }
        return Bitmap.createScaledBitmap(bitmap, size, size, true);
    }

    /**
     * Returns the badge drawable when this peer should carry one. The first call only starts
     * the asynchronous check; a later UI refresh shows the badge once the answer arrives.
     */
    public Drawable getBadgeDrawable(long userId) {
        if (!isEnabled() || userId <= 0) {
            return null;
        }
        check(userId);
        refreshBadgeImage();
        if (!hasBadge(userId)) {
            FileLog.d(LOG_TAG + "user " + userId + " has=false (pending or not listed)");
            return null;
        }
        Context context = ApplicationLoader.applicationContext;
        int size = AndroidUtilities.dp(14);
        if (size <= 0) {
            size = 14;
        }
        Bitmap bitmap = loadBadgeBitmap(size);
        if (bitmap != null && context != null) {
            return new android.graphics.drawable.BitmapDrawable(context.getResources(), bitmap);
        }
        // Before the first successful download, keep the old check badge visible.
        if (context == null) {
            return null;
        }
        Drawable drawable = ContextCompat.getDrawable(context, R.drawable.hihigram_badge_check);
        if (drawable != null) {
            drawable = drawable.mutate();
            drawable.setColorFilter(Theme.getColor(Theme.key_actionBarDefaultTitle), PorterDuff.Mode.SRC_IN);
            int w = Math.round(drawable.getIntrinsicWidth() * 0.85f);
            int h = Math.round(drawable.getIntrinsicHeight() * 0.85f);
            drawable.setBounds(0, 0, w, h);
        }
        return drawable;
    }
}
