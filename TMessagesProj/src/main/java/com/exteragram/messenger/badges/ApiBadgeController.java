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

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import org.json.JSONObject;

import xyz.nextalone.nagram.NaConfig;

/**
 * Fetches badge state from the Hihigram badge service and caches it per user id.
 * The setting {@code ApiBadge} controls whether badges are shown at all.
 */
public final class ApiBadgeController {

    public static final ApiBadgeController INSTANCE = new ApiBadgeController();

    private static final String ENDPOINT = "https://project-33dtd.vercel.app/api/tg-badge?check=";

    private final ConcurrentHashMap<Long, Boolean> cache = new ConcurrentHashMap<>();
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    private ApiBadgeController() {
    }

    public boolean isEnabled() {
        try {
            return NaConfig.INSTANCE.getApiBadge().Bool();
        } catch (Throwable e) {
            return true;
        }
    }

    /** Returns the cached badge state. Never performs network work on the caller thread. */
    public boolean hasBadge(long userId) {
        return isEnabled() && userId > 0 && Boolean.TRUE.equals(cache.get(userId));
    }

    /** Starts an asynchronous check if this user has not been checked yet. */
    public void check(long userId) {
        if (!isEnabled() || userId <= 0 || cache.containsKey(userId) || !inFlight.add(userId)) {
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
        });
    }

    /** Invalidates cached state, e.g. when the setting is toggled. */
    public void clearCache() {
        cache.clear();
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
        Drawable drawable = ContextCompat.getDrawable(ApplicationLoader.applicationContext, R.drawable.menu_supporter_badge);
        if (drawable != null) {
            drawable = drawable.mutate();
            drawable.setColorFilter(Theme.getColor(Theme.key_actionBarDefaultTitle), PorterDuff.Mode.SRC_IN);
        }
        return drawable;
    }
}
