package tw.nekomimi.nekogram.proxy;

import android.app.Activity;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;

import xyz.nextalone.nagram.NaConfig;

/** Keeps the channel promoted by an MTProto proxy out of the chat list. */
public final class HihigramProxySponsorHider {

    private static final String PREFS_NAME = "hihigram_proxy";
    private static final String KEY_APPLIED = "sponsor_hidden_applied";

    private HihigramProxySponsorHider() {
    }

    public static boolean isEnabled() {
        return NaConfig.INSTANCE.getHihigramHideProxySponsor().Bool();
    }

    public static void setEnabled(boolean enabled, int account) {
        NaConfig.INSTANCE.getHihigramHideProxySponsor().setConfigBool(enabled);
        apply(enabled, account, true);
    }

    /** Applies the preference once per change; normal startup doesn't reload dialogs needlessly. */
    public static void ensureApplied(int account) {
        SharedPreferences prefs = preferences();
        if (prefs.getBoolean(KEY_APPLIED, false) == isEnabled()) {
            return;
        }
        apply(isEnabled(), account, false);
    }

    private static void apply(boolean enabled, int account, boolean force) {
        preferences().edit().putBoolean(KEY_APPLIED, enabled).commit();
        if (enabled || force) {
            clearStoredPromoDialog();
            refresh(account);
        }
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE);
    }

    private static void clearStoredPromoDialog() {
        final SharedPreferences.Editor editor = MessagesController.getGlobalMainSettings().edit();
        editor.remove("proxy_dialog");
        editor.remove("proxyDialogAddress");
        editor.putInt("promo_dialog_type", MessagesController.PROMO_TYPE_OTHER);
        editor.putInt("nextPromoInfoCheckTime", 0);
        editor.commit();
    }

    private static void refresh(int account) {
        MessagesController.getInstance(account).checkPromoInfo(true);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload, true);
    }
}
