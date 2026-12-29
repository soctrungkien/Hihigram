package org.telegram.messenger.hihigram;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.hihigram.HihigramToolsActivity;

import java.util.ArrayList;
import java.util.List;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Command Palette / Quick Actions (new idea 14): a searchable list of common
 * actions usable from the palette screen, Quick Settings tile and shortcuts.
 */
public final class HihigramCommandPalette {
    public static final int ACTION_OPEN_TOOLS = 1;
    public static final int ACTION_TOGGLE_GHOST = 2;
    public static final int ACTION_TOGGLE_SCREEN_GUARD = 3;
    public static final int ACTION_SCREENSHOT_GUARD = 4;
    public static final int ACTION_PANIC_HIDE = 5;
    public static final int ACTION_TOGGLE_ANONYMOUS = 6;
    public static final int ACTION_OPEN_BACKUP = 7;
    public static final int ACTION_OPEN_AUTOMATION = 8;
    public static final int ACTION_OPEN_READER = 9;
    public static final int ACTION_OPEN_COMMAND_HISTORY = 10;

    public static final class Command {
        public final int id;
        public final int titleRes;
        public final int iconRes;

        Command(int id, int titleRes, int iconRes) {
            this.id = id;
            this.titleRes = titleRes;
            this.iconRes = iconRes;
        }
    }

    private HihigramCommandPalette() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.CMDPAL_ENABLED, true);
    }

    public static List<Command> commands() {
        List<Command> list = new ArrayList<>();
        list.add(new Command(ACTION_OPEN_TOOLS, R.string.HihigramCmdPalOpenTools, R.drawable.msg_settings));
        list.add(new Command(ACTION_TOGGLE_GHOST, R.string.HihigramCmdPalToggleGhost, R.drawable.msg_secret));
        list.add(new Command(ACTION_TOGGLE_SCREEN_GUARD, R.string.HihigramCmdPalToggleScreenGuard, R.drawable.msg_secret));
        list.add(new Command(ACTION_SCREENSHOT_GUARD, R.string.HihigramCmdPalScreenshotGuard, R.drawable.msg_gallery));
        list.add(new Command(ACTION_PANIC_HIDE, R.string.HihigramCmdPalPanicHide, R.drawable.msg_delete));
        list.add(new Command(ACTION_TOGGLE_ANONYMOUS, R.string.HihigramCmdPalToggleAnonymous, R.drawable.msg_secret));
        list.add(new Command(ACTION_OPEN_BACKUP, R.string.HihigramCmdPalOpenBackup, R.drawable.msg_saved));
        list.add(new Command(ACTION_OPEN_AUTOMATION, R.string.HihigramCmdPalOpenAutomation, R.drawable.msg_settings));
        list.add(new Command(ACTION_OPEN_READER, R.string.HihigramCmdPalOpenReader, R.drawable.msg_channel));
        list.add(new Command(ACTION_OPEN_COMMAND_HISTORY, R.string.HihigramCmdPalOpenHistory, R.drawable.msg_info));
        return list;
    }

    public static List<Command> filter(String query) {
        List<Command> all = commands();
        if (TextUtils.isEmpty(query)) {
            return all;
        }
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        List<Command> result = new ArrayList<>();
        for (Command command : all) {
            String title = LocaleController.getString(command.titleRes).toLowerCase(java.util.Locale.ROOT);
            if (title.contains(q) || String.valueOf(command.id).contains(q)) {
                result.add(command);
            }
        }
        return result;
    }

    public static String title(Command command) {
        return LocaleController.getString(command.titleRes);
    }

    public static boolean execute(Context context, int actionId) {
        if (!isEnabled() || context == null) {
            return false;
        }
        switch (actionId) {
            case ACTION_OPEN_TOOLS:
                openFragment(context, "tools");
                return true;
            case ACTION_TOGGLE_GHOST:
                NekoConfig.toggleGhostMode();
                record(actionId);
                return true;
            case ACTION_TOGGLE_SCREEN_GUARD:
                HihigramPrefs.toggleBool(HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED, false);
                record(actionId);
                return true;
            case ACTION_SCREENSHOT_GUARD:
                HihigramPrefs.toggleBool(HihigramFeatureKeys.PRIVACY_SCREENSHOT_GUARD, false);
                record(actionId);
                return true;
            case ACTION_PANIC_HIDE:
                HihigramPrefs.setBool(HihigramFeatureKeys.HIDE_ARCHIVE_FROM_CHATS, true);
                HihigramPrefs.setBool(HihigramFeatureKeys.FORCE_HIDE_LOCK_SCREEN_POPUP, true);
                HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED, true);
                HihigramPrefs.setBool(HihigramFeatureKeys.SCREEN_PRIVACY_ALL, true);
                record(actionId);
                return true;
            case ACTION_TOGGLE_ANONYMOUS:
                boolean next = !HihigramPrefs.getBool(HihigramFeatureKeys.MISC_QUICK_TOGGLE_ANONYMOUS, false);
                HihigramPrefs.setBool(HihigramFeatureKeys.MISC_QUICK_TOGGLE_ANONYMOUS, next);
                HihigramPrefs.setBool(HihigramFeatureKeys.QS_TILE_ANONYMOUS, next);
                record(actionId);
                return true;
            case ACTION_OPEN_BACKUP:
                openFragment(context, "backup");
                return true;
            case ACTION_OPEN_AUTOMATION:
                openFragment(context, "automation");
                return true;
            case ACTION_OPEN_READER:
                openFragment(context, "reader");
                return true;
            case ACTION_OPEN_COMMAND_HISTORY:
                openFragment(context, "palette");
                return true;
            default:
                return false;
        }
    }

    private static volatile String pendingDestination;

    private static void openFragment(Context context, String destination) {
        pendingDestination = destination;
        try {
            Intent intent = new Intent(context, LaunchActivity.class);
            intent.setAction(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.putExtra("hihigram_open", destination);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            context.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    public static void setPendingDestination(String destination) {
        pendingDestination = destination;
    }

    /** Consumed by LaunchActivity.onResume to present a requested destination page. */
    public static org.telegram.ui.ActionBar.BaseFragment consumePendingFragment() {
        String destination = pendingDestination;
        pendingDestination = null;
        if (TextUtils.isEmpty(destination)) {
            return null;
        }
        try {
            switch (destination) {
                case "backup":
                    return new org.telegram.ui.hihigram.HihigramBackupHubActivity();
                case "automation":
                    return new org.telegram.ui.hihigram.HihigramAutomationActivity();
                case "reader":
                    return new org.telegram.ui.hihigram.HihigramReader2Activity();
                case "palette":
                    return new org.telegram.ui.hihigram.HihigramCommandPaletteActivity();
                case "tools":
                default:
                    return new HihigramToolsActivity();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static void record(int actionId) {
        String existing = HihigramPrefs.getString(HihigramFeatureKeys.CMDPAL_RECENT, "");
        List<String> items = new ArrayList<>();
        items.add(String.valueOf(actionId));
        if (!TextUtils.isEmpty(existing)) {
            for (String part : existing.split(",")) {
                if (!part.equals(String.valueOf(actionId)) && items.size() < 12) {
                    items.add(part);
                }
            }
        }
        HihigramPrefs.setString(HihigramFeatureKeys.CMDPAL_RECENT, HihigramPrefs.joinCsv(items));
    }

    public static List<Integer> recent() {
        List<Integer> result = new ArrayList<>();
        for (String part : HihigramPrefs.getCsvSet(HihigramFeatureKeys.CMDPAL_RECENT)) {
            try {
                result.add(Integer.parseInt(part));
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    public static int openDestination() {
        return UserConfig.selectedAccount;
    }

    public static Class<?> toolsClass() {
        return HihigramToolsActivity.class;
    }
}
