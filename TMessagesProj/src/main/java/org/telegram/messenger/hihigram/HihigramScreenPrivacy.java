package org.telegram.messenger.hihigram;

import android.app.Activity;
import android.view.Window;
import android.view.WindowManager;

import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.LaunchActivity;

import java.util.WeakHashMap;

/** Applies FLAG_SECURE according to P0-7 screen privacy preferences. */
public final class HihigramScreenPrivacy {
    public static final String CATEGORY_CHATS = "chats";
    public static final String CATEGORY_SETTINGS = "settings";
    public static final String CATEGORY_MEDIA = "media";

    /** Windows where Hihigram added FLAG_SECURE so we only clear our own flag. */
    private static final WeakHashMap<Window, Boolean> securedWindows = new WeakHashMap<>();

    private HihigramScreenPrivacy() {
    }

    public static boolean shouldProtect(String category) {
        if (!HihigramPrivacyCenter.isScreenPrivacyEnabled()) {
            return false;
        }
        if (HihigramPrivacyCenter.screenPrivacyAll()) {
            return true;
        }
        if (CATEGORY_CHATS.equals(category)) {
            return HihigramPrivacyCenter.screenPrivacyChats();
        }
        if (CATEGORY_SETTINGS.equals(category)) {
            return HihigramPrivacyCenter.screenPrivacySettings();
        }
        if (CATEGORY_MEDIA.equals(category)) {
            return HihigramPrivacyCenter.screenPrivacyMedia();
        }
        return false;
    }

    /** Applies or clears FLAG_SECURE for the given screen category. */
    public static void applyFor(Activity activity, String category) {
        if (activity == null || activity.getWindow() == null) {
            return;
        }
        Window window = activity.getWindow();
        boolean protect = shouldProtect(category);
        if (protect) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            securedWindows.put(window, Boolean.TRUE);
        } else if (Boolean.TRUE.equals(securedWindows.remove(window))) {
            boolean keepForTelegram = SharedConfig.passcodeHash != null
                    && SharedConfig.passcodeHash.length() > 0 && !SharedConfig.allowScreenCapture;
            if (!keepForTelegram) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            }
        }
    }

    /** Detects the current screen category and applies FLAG_SECURE accordingly. */
    public static void apply(Activity activity) {
        if (activity == null) {
            return;
        }
        applyFor(activity, detectCategory(activity));
    }

    public static void applyForFragment(Activity activity, BaseFragment fragment) {
        applyFor(activity, categoryForFragment(fragment));
    }

    public static String detectCategory(Activity activity) {
        if (!(activity instanceof LaunchActivity)) {
            return categoryForActivityName(activity);
        }
        try {
            BaseFragment fragment = ((LaunchActivity) activity).getActionBarLayout().getLastFragment();
            return categoryForFragment(fragment);
        } catch (Throwable ignored) {
            return CATEGORY_CHATS;
        }
    }

    public static String categoryForFragment(BaseFragment fragment) {
        if (fragment == null) {
            return null;
        }
        String name = fragment.getClass().getName();
        String simpleName = fragment.getClass().getSimpleName();
        if (name.startsWith("org.telegram.ui.hihigram.")
                || name.startsWith("tw.nekomimi.nekogram.settings.")
                || name.startsWith("tw.nekomimi.nekogram.hihigram.")
                || (name.startsWith("org.telegram.ui.")
                && (simpleName.equals("SettingsActivity")
                || simpleName.equals("NekoSettingsActivity")
                || simpleName.equals("TwoStepVerificationActivity")
                || simpleName.equals("SessionsActivity")
                || simpleName.equals("PrivacySettingsActivity")
                || simpleName.equals("NotificationsSettingsActivity")))) {
            return CATEGORY_SETTINGS;
        }
        if (simpleName.contains("Media")
                || simpleName.contains("Gallery")
                || simpleName.contains("PhotoViewer")
                || simpleName.contains("Story")
                || simpleName.contains("Viewer")) {
            return CATEGORY_MEDIA;
        }
        if (simpleName.contains("Chat")
                || simpleName.contains("Dialog")
                || simpleName.contains("Topic")
                || simpleName.equals("ProfileActivity")
                || simpleName.equals("MainTabsActivity")) {
            return CATEGORY_CHATS;
        }
        return null;
    }

    private static String categoryForActivityName(Activity activity) {
        String name = activity.getClass().getSimpleName();
        if (name.contains("PhotoViewer") || name.contains("Media") || name.contains("Gallery")) {
            return CATEGORY_MEDIA;
        }
        if (name.contains("Settings")) {
            return CATEGORY_SETTINGS;
        }
        return null;
    }
}
