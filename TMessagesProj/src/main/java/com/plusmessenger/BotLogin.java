/*
 * This is the source code of Telegram for Android v. 1.3.2.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013.
 */

package com.plusmessenger;

import android.app.Activity;
import android.content.Context;
import android.util.Log;

import org.telegram.messenger.FileLog;

/**
 * Minimal adapter for the "bot login" feature ported from Plus Messenger.
 *
 * Plus Messenger (rafalense/Plus-Messenger, master, SHA d24f9906ac...,
 * 2019-02-07) does not actually ship a dedicated bot-login flow: its
 * LoginActivity only performs the standard phone-number / SMS-code login.
 * The closest bot-related code in Plus Messenger is the "Bots" dialog tab
 * and bot shortcut handling, neither of which is a login path.
 *
 * Hihigram also has no auth.importBotAuthorization (or equivalent) method
 * in its TL layer, so a real bot-token login cannot be implemented here
 * without the underlying MTProto API. This class therefore exposes the
 * hook points and a safe no-op entry so callers compile and run, while
 * clearly reporting that the feature is not available in this port.
 */
public final class BotLogin {

    private static final String TAG = "PlusMessenger.BotLogin";

    private BotLogin() {
    }

    /**
     * Hook called from LaunchActivity.onCreate. Reserved for future
     * bot-login entry points (deep links, drawer items, etc.).
     */
    public static void onLaunchActivityCreated(Activity activity) {
        if (activity == null) {
            return;
        }
        FileLog.d(TAG + ": launch activity created, bot login unavailable in this port");
    }

    /**
     * Whether bot login is actually supported by the current Hihigram build.
     */
    public static boolean isSupported() {
        return false;
    }

    /**
     * Safe no-op entry. Real implementation would require
     * auth.importBotAuthorization in the TL layer, which is absent.
     */
    public static void show(Context context) {
        if (context == null) {
            return;
        }
        Log.w(TAG, "Bot login is not supported by this Hihigram build");
        FileLog.e(TAG + ": bot login not supported");
    }
}
```

Now hook.<|end|><|start|>start to=edit<|channel|>analysis <|constrain|>xml<|message|><rfl:parameter name="path">
C:\Users\Admin\Desktop\Hihigram\TMessagesProj\src\main\java\org\telegram\ui\LaunchActivity.java