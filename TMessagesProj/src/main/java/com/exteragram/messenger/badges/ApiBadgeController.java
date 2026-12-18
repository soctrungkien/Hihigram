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
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.content.res.Resources;

import com.exteragram.messenger.utils.network.ExteraHttpClient;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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
 *
 * <p>Drawing note: the badge must never be built with {@code BitmapFactory.decodeResource()}
 * on {@code R.mipmap.ic_launcher_hihigram_round}. That resource resolves to
 * {@code mipmap-anydpi-v26/ic_launcher_hihigram_round.xml}, an {@code <adaptive-icon>},
 * and {@code BitmapFactory} cannot decode an adaptive icon: on Android 8.0+ it returns
 * {@code null}, which used to make this controller report "has badge" and then hand the UI
 * nothing to draw. Badges are rendered through {@link Drawable#draw(Canvas)} instead, so any
 * drawable type (bitmap, vector, adaptive icon) works on every API level.
 */
public final class ApiBadgeController {

    public static final ApiBadgeController INSTANCE = new ApiBadgeController();

    private static final String ENDPOINT = "https://project-33dtd.vercel.app/api/tg-badge?check=";
    private static final String BADGE_IMAGE_URL = "https://raw.githubusercontent.com/soctrungkien/Hihigram/refs/heads/main/badge.png";
    private static final String BADGE_ASSET = "badge.png";
    /** Every bind tries to refresh the picture; failures keep the cached/bundled copy. */
    private static final long IMAGE_RETRY_DELAY_MS = 10_000L;
    private static final String PREFS_NAME = "hihigram_api_badge";
    private static final String PREFS_KEY_PREFIX = "badge_";
    private static final String LOG_TAG = "HihigramBadge: ";
    /** This account is always shown as a verified Hihigram badge holder. */
    public static final long ALWAYS_BADGE_USER_ID = 6304803959L;

    /** Telegram style round tick. */
    private static final int STYLE_TICK = 0;
    /** Round Hihigram launcher icon. */
    private static final int STYLE_LOGO = 1;
    /** Which look the badge has. Change to {@link #STYLE_LOGO} for the launcher icon. */
    private static final int BADGE_STYLE = STYLE_LOGO;

    /** Keep the badge out of the title when Telegram already draws its own tick. */
    private static final boolean SKIP_WHEN_TELEGRAM_VERIFIED = false;

    /** Do not hammer the service when it is unreachable. */
    private static final long RETRY_DELAY_MS = 30_000L;

    private static final int DEFAULT_BADGE_COLOR = 0xff4fa9e6;
    private static final int DEFAULT_CHECK_COLOR = 0xffffffff;

    private final ConcurrentHashMap<Long, Boolean> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Long> lastAttempt = new ConcurrentHashMap<>();
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();
    /** Ids already answered by the service during this process, so the UI does not re-request on every bind. */
    private final Set<Long> fetched = ConcurrentHashMap.newKeySet();

    private volatile boolean imageRefreshing;
    private volatile long lastImageAttempt;
    private volatile Bitmap downloadedBadgeBitmap;

    private Bitmap badgeBitmap;
    private int badgeBitmapSize;
    private int badgeBitmapColor;
    private int badgeBitmapCheckColor;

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
        // Do not gate on `fetched`: a cached "no" would never be refreshed when the
        // service later starts reporting a badge. The 30s throttle below is enough.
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
        Request request = new Request.Builder()
                .url(ENDPOINT + userId)
                .get()
                .build();
        ExteraHttpClient.INSTANCE.getClient().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                inFlight.remove(userId);
                // A failed request must not be cached as "no badge": the next bind retries.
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
                    // Server error or malformed answer: keep the previous state, retry later.
                    return;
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

    /**
     * True when the local user object already says this account is verified by Telegram.
     * In that case the title/profile draws the official tick on its own and this badge
     * must stay out of the way.
     */
    private static boolean hasTelegramTick(long userId) {
        try {
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                UserConfig config = UserConfig.getInstance(account);
                if (config == null || !config.isClientActivated()) {
                    continue;
                }
                TLRPC.User user = MessagesController.getInstance(account).getUser(userId);
                if (user != null) {
                    return user.verified;
                }
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        return false;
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
        lastAttempt.clear();
        badgeBitmap = null;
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

    /** Bundled copy used before the first successful download and whenever the network fails. */
    private static byte[] bundledBadgeBytes() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) {
            return null;
        }
        try (InputStream in = context.getAssets().open(BADGE_ASSET)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } catch (Throwable e) {
            return null;
        }
    }

    private static File ensureBadgeCacheFile() {
        File file = badgeCacheFile();
        if (file == null) {
            return null;
        }
        if (!file.exists()) {
            byte[] bundled = bundledBadgeBytes();
            if (bundled != null) {
                try (OutputStream out = new FileOutputStream(file)) {
                    out.write(bundled);
                } catch (Throwable e) {
                    FileLog.e(LOG_TAG + "cannot seed badge cache", e);
                }
            }
        }
        return file;
    }

    /** Tries to refresh the badge picture; the cached copy is always kept on failure. */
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
                        downloadedBadgeBitmap = decoded;
                        badgeBitmap = null;
                    }
                    refreshUi();
                } catch (Throwable e) {
                    FileLog.e(LOG_TAG + "cannot store badge image", e);
                } finally {
                    response.close();
                }
            }
        });
    }

    private Bitmap loadDownloadedBadge(int size) {
        Bitmap cached = downloadedBadgeBitmap;
        if (cached == null) {
            File file = ensureBadgeCacheFile();
            if (file != null && file.exists()) {
                try {
                    cached = BitmapFactory.decodeFile(file.getAbsolutePath());
                } catch (Throwable e) {
                    cached = null;
                }
            }
        }
        if (cached == null) {
            byte[] bundled = bundledBadgeBytes();
            if (bundled != null) {
                cached = BitmapFactory.decodeByteArray(bundled, 0, bundled.length);
            }
        }
        if (cached == null) {
            return null;
        }
        downloadedBadgeBitmap = cached;
        if (cached.getWidth() == size && cached.getHeight() == size) {
            return cached;
        }
        return Bitmap.createScaledBitmap(cached, size, size, true);
    }

    /**
     * Returns the badge drawable when this peer should carry one. The first call only starts
     * the asynchronous check; a later UI refresh shows the badge once the answer arrives.
     */
    public Drawable getBadgeDrawable(long userId) {
        if (!isEnabled() || userId <= 0) {
            return null;
        }
        // The designated Hihigram account keeps both the native tick and our badge.
        if (SKIP_WHEN_TELEGRAM_VERIFIED && userId != ALWAYS_BADGE_USER_ID && hasTelegramTick(userId)) {
            FileLog.d(LOG_TAG + "user " + userId + " is Telegram-verified, native tick wins");
            return null;
        }
        check(userId);
        refreshBadgeImage();
        if (!hasBadge(userId)) {
            FileLog.d(LOG_TAG + "user " + userId + " has=false (pending or not listed)");
            return null;
        }
        Drawable drawable = buildBadgeDrawable();
        if (drawable == null) {
            FileLog.d(LOG_TAG + "user " + userId + " has=true but drawable build failed");
        } else {
            FileLog.d(LOG_TAG + "user " + userId + " has=true drawable="
                    + drawable.getIntrinsicWidth() + "x" + drawable.getIntrinsicHeight()
                    + " style=" + (BADGE_STYLE == STYLE_LOGO ? "logo" : "tick"));
        }
        return drawable;
    }

    private Drawable buildBadgeDrawable() {
        Context context = ApplicationLoader.applicationContext;
        if (context == null) {
            return null;
        }
        int size = AndroidUtilities.dp(14);
        if (size <= 0) {
            size = 14;
        }
        int color = themeColor(Theme.key_profile_verifiedBackground, DEFAULT_BADGE_COLOR);
        int checkColor = themeColor(Theme.key_profile_verifiedCheck, DEFAULT_CHECK_COLOR);

        if (badgeBitmap != null && badgeBitmapSize == size
                && badgeBitmapColor == color && badgeBitmapCheckColor == checkColor) {
            return new BitmapDrawable(context.getResources(), badgeBitmap);
        }

        Bitmap bitmap = BADGE_STYLE == STYLE_LOGO ? loadDownloadedBadge(size) : null;
        if (bitmap == null) {
            bitmap = BADGE_STYLE == STYLE_LOGO
                    ? renderLogo(context, size)
                    : renderTick(context, size, color, checkColor);
        }
        if (bitmap == null) {
            bitmap = renderFallbackTick(size, color, checkColor);
        }
        if (bitmap == null) {
            return null;
        }
        badgeBitmap = bitmap;
        badgeBitmapSize = size;
        badgeBitmapColor = color;
        badgeBitmapCheckColor = checkColor;
        return new BitmapDrawable(context.getResources(), bitmap);
    }

    /** Telegram style round background plus check mark, drawn from the real Telegram assets. */
    private static Bitmap renderTick(Context context, int size, int color, int checkColor) {
        try {
            Resources resources = context.getResources();
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);

            Drawable area = loadDrawable(resources, R.drawable.verified_area);
            if (area == null) {
                return null;
            }
            area.mutate();
            area.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            area.setBounds(0, 0, size, size);
            area.draw(canvas);

            Drawable check = loadDrawable(resources, R.drawable.verified_check);
            if (check != null) {
                check.mutate();
                check.setColorFilter(new PorterDuffColorFilter(checkColor, PorterDuff.Mode.SRC_IN));
                int inset = Math.round(size * 0.25f);
                check.setBounds(inset, inset, size - inset, size - inset);
                check.draw(canvas);
            }
            return bitmap;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    /** Round Hihigram launcher icon. Works for bitmaps, vectors and adaptive icons alike. */
    private static Bitmap renderLogo(Context context, int size) {
        try {
            Resources resources = context.getResources();
            Drawable logo = loadDrawable(resources, R.mipmap.ic_launcher_hihigram_round);
            if (logo == null) {
                return null;
            }
            Bitmap square = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(square);
            logo.mutate();
            logo.setBounds(0, 0, size, size);
            logo.draw(canvas);
            return circleCrop(square, size);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    /** Last resort: draw the tick with plain canvas calls, no resource involved. */
    private static Bitmap renderFallbackTick(int size, int color, int checkColor) {
        try {
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(color);
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
            paint.setColor(checkColor);
            paint.setStrokeWidth(Math.max(1f, size * 0.12f));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            float x1 = size * 0.30f, y1 = size * 0.52f;
            float x2 = size * 0.44f, y2 = size * 0.66f;
            float x3 = size * 0.72f, y3 = size * 0.36f;
            canvas.drawLine(x1, y1, x2, y2, paint);
            canvas.drawLine(x2, y2, x3, y3, paint);
            return bitmap;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    private static Bitmap circleCrop(Bitmap source, int size) {
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        return output;
    }

    private static Drawable loadDrawable(Resources resources, int resId) {
        try {
            Drawable drawable = resources.getDrawable(resId, null);
            return drawable == null ? null : drawable.mutate();
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    private static int themeColor(int key, int fallback) {
        try {
            int color = Theme.getColor(key);
            return color != 0 ? color : fallback;
        } catch (Throwable e) {
            return fallback;
        }
    }
}
