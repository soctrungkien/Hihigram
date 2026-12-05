package tw.nekomimi.nekogram.helpers;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;

import com.radolyn.ayugram.controllers.AyuGhostController;
import com.radolyn.ayugram.utils.AyuGhostPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;

import xyz.nextalone.nagram.NaConfig;

/**
 * Opt-in extra history reading on chat open. This does not replace or disable Telegram's normal
 * visible-message reading, change Ayu privacy settings, or send messages.
 */
public final class HihigramAutoRead {
    public static final int MODE_INHERIT = 0;
    public static final int MODE_NEVER = 1;
    public static final int MODE_READ_ALL = 2;

    private static final String DIALOG_PREFIX = "dialog_";

    private HihigramAutoRead() {
    }

    /** Capture this when creating a screen/open operation, not inside a delayed callback. */
    public static long getOwnerId(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            return 0;
        }
        UserConfig config = UserConfig.getInstance(account);
        return config.isClientActivated() ? config.getClientUserId() : 0;
    }

    public static boolean isCurrentOwner(int account, long expectedOwnerId) {
        return expectedOwnerId > 0 && getOwnerId(account) == expectedOwnerId;
    }

    /** The existing shared default remains off on a fresh installation. */
    public static boolean isDefaultEnabled() {
        return NaConfig.INSTANCE.getAutoRead().Bool();
    }

    /** UI writes must retain both the original account slot and the original owner. */
    public static boolean setDefaultEnabled(int account, long expectedOwnerId, boolean enabled) {
        if (!canWrite(account, expectedOwnerId)) {
            return false;
        }
        NaConfig.INSTANCE.getAutoRead().setConfigBool(enabled);
        return true;
    }

    /**
     * Resolves only the per-chat policy. A true result is NOT permission to issue a read request;
     * use markOnOpen for foreground, view-mode, topic and privacy validation.
     */
    public static boolean isEnabledForDialog(int account, long dialogId) {
        long ownerId = getOwnerId(account);
        if (ownerId == 0 || !isCloudDialogId(dialogId)) {
            return false;
        }
        int mode = getDialogMode(account, ownerId, dialogId);
        return isCurrentOwner(account, ownerId) && (mode == MODE_READ_ALL
                || (mode == MODE_INHERIT && isDefaultEnabled()));
    }

    public static int getDialogMode(int account, long expectedOwnerId, long dialogId) {
        SharedPreferences preferences = preferences(account, expectedOwnerId);
        if (preferences == null || !isCloudDialogId(dialogId)) {
            return MODE_INHERIT;
        }
        try {
            int mode = preferences.getInt(DIALOG_PREFIX + dialogId, MODE_INHERIT);
            // A malformed explicit rule must never silently opt a chat in via the global default.
            return isMode(mode) ? mode : MODE_NEVER;
        } catch (ClassCastException ignored) {
            return MODE_NEVER;
        }
    }

    /** Inherit is represented by absence. Removing an old/unsupported chat's rule is always safe. */
    public static boolean setDialogMode(int account, long expectedOwnerId, long dialogId, int mode) {
        if (!canWrite(account, expectedOwnerId) || !isCloudDialogId(dialogId) || !isMode(mode)
                || (mode == MODE_READ_ALL && !isSupportedDialog(account, dialogId))) {
            return false;
        }
        SharedPreferences preferences = preferences(account, expectedOwnerId);
        if (preferences == null) {
            return false;
        }
        SharedPreferences.Editor editor = preferences.edit();
        if (mode == MODE_INHERIT) {
            editor.remove(DIALOG_PREFIX + dialogId);
        } else {
            editor.putInt(DIALOG_PREFIX + dialogId, mode);
        }
        editor.apply();
        return true;
    }

    /** Includes malformed explicit rules so the management screen can remove them. */
    public static ArrayList<Long> getDialogOverrides(int account, long expectedOwnerId) {
        ArrayList<Long> result = new ArrayList<>();
        SharedPreferences preferences = preferences(account, expectedOwnerId);
        if (preferences == null) {
            return result;
        }
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (!entry.getKey().startsWith(DIALOG_PREFIX)
                    || Integer.valueOf(MODE_INHERIT).equals(entry.getValue())) {
                continue;
            }
            try {
                long dialogId = Long.parseLong(entry.getKey().substring(DIALOG_PREFIX.length()));
                if (isCloudDialogId(dialogId)) {
                    result.add(dialogId);
                }
            } catch (NumberFormatException ignored) {
                // Ignore invalid local keys; resetDialogOverrides can still remove them.
            }
        }
        Collections.sort(result);
        return isCurrentOwner(account, expectedOwnerId) ? result : new ArrayList<>();
    }

    /** Reset only this account owner's overrides; never change the shared default or Ayu settings. */
    public static boolean resetDialogOverrides(int account, long expectedOwnerId) {
        if (!canWrite(account, expectedOwnerId)) {
            return false;
        }
        SharedPreferences preferences = preferences(account, expectedOwnerId);
        if (preferences == null) {
            return false;
        }
        preferences.edit().clear().apply();
        return true;
    }

    /**
     * Conservative eligibility for this feature. Topics, forums (including bot/mono forums),
     * communities, secret chats, migrated/left chats, and unknown peers are deliberately skipped.
     * Must be called on the UI thread because MessagesController's peer caches are UI-owned.
     */
    public static boolean isSupportedDialog(int account, long dialogId) {
        if (!isUiThread() || getOwnerId(account) == 0 || !isCloudDialogId(dialogId)) {
            return false;
        }
        MessagesController controller = MessagesController.getInstance(account);
        if (controller.isForum(dialogId) || controller.isMonoForum(dialogId)
                || controller.isCommunity(dialogId)) {
            return false;
        }
        if (DialogObject.isUserDialog(dialogId)) {
            TLRPC.User user = controller.getUser(dialogId);
            return !UserObject.isDeleted(user) && !user.min && !UserObject.isReplyUser(user)
                    && !UserObject.isAnonymous(user) && !UserObject.isBotForum(user);
        }
        TLRPC.Chat chat = controller.getChat(-dialogId);
        return chat != null && !chat.min && ChatObject.isInChat(chat)
                && !ChatObject.isKickedFromChat(chat) && chat.migrated_to == null
                && (!ChatObject.isChannel(chat) || chat.access_hash != 0);
    }

    /**
     * Readiness only: no settings/privacy changes, unread mutation, network call or scheduling.
     * ChatActivity may briefly wait for focus and the initial dialog cache before consuming its
     * single open attempt. Empty, already-read chats are ready too, so later arrivals are not read.
     */
    public static boolean isReadyOnOpen(ChatActivity chat, long expectedOwnerId) {
        if (!isUiThread() || chat == null) {
            return false;
        }
        int account = chat.getCurrentAccount();
        long dialogId = chat.getDialogId();
        if (UserConfig.selectedAccount != account || !isCurrentOwner(account, expectedOwnerId)
                || !isForeground() || !chat.isFullyVisible || !chat.openAnimationEnded
                || !LaunchActivity.isHihigramActiveFragment(chat) || chat.isInBubbleMode()
                || chat.isInsideContainer || chat.getChatMode() != ChatActivity.MODE_DEFAULT
                || chat.isInScheduleMode() || chat.isReport() || chat.isSecretChat()
                || chat.isTopic || chat.getTopicId() != 0 || chat.getThreadId() != 0
                || chat.isThreadChat() || chat.isInBotForumMode() || chat.isFeedSearch()
                || (chat.getVisibleDialog() != null && chat.getVisibleDialog().isShowing())) {
            return false;
        }
        View view = chat.getFragmentView();
        if (view == null || !view.hasWindowFocus()) {
            return false;
        }
        TLRPC.Dialog dialog = MessagesController.getInstance(account).dialogs_dict.get(dialogId);
        return dialog instanceof TLRPC.TL_dialog && dialog.id == dialogId
                && DialogObject.getPeerDialogId(dialog.peer) == dialogId && dialog.top_message >= 0
                && dialog.top_message != Integer.MAX_VALUE
                && (dialog.top_message > 0 || dialog.unread_count <= 0 && !dialog.unread_mark);
    }

    /**
     * Call once from the chat-open lifecycle on the UI thread, after readiness is established.
     * expectedOwnerId must have been captured when this ChatActivity was created. Keeping the
     * fragment reference and owner snapshot rejects callbacks belonging to a previous open/login.
     * No work is scheduled or retried here. False leaves normal visible-message reading unchanged.
     * In particular, a topic NEVER falls back to a whole-dialog top message.
     */
    public static boolean markOnOpen(ChatActivity chat, long expectedOwnerId) {
        if (!isReadyOnOpen(chat, expectedOwnerId)) {
            return false;
        }
        int account = chat.getCurrentAccount();
        long dialogId = chat.getDialogId();
        if (!isSupportedDialog(account, dialogId) || !isEnabledForDialog(account, dialogId)
                || !allowsExtraRead(account, dialogId)) {
            return false;
        }
        MessagesController controller = MessagesController.getInstance(account);
        TLRPC.Dialog dialog = controller.dialogs_dict.get(dialogId);
        if (dialog.top_message <= 0 || dialog.unread_count <= 0 && !dialog.unread_mark) {
            return false;
        }
        // Check privacy before markDialogAsRead: that API also changes LOCAL unread state before
        // its network request reaches Ayu's interceptor. Never use the bypass/allow-read mechanism.
        if (!isCurrentOwner(account, expectedOwnerId) || UserConfig.selectedAccount != account
                || !isForeground() || !allowsExtraRead(account, dialogId)) {
            return false;
        }
        controller.markDialogAsRead(dialogId, dialog.top_message, 0,
                Math.max(0, dialog.last_message_date), false, 0L, 0, true, 0);
        return true;
    }

    private static boolean allowsExtraRead(int account, long dialogId) {
        AyuGhostController ghost = AyuGhostController.getInstance(account);
        return !ghost.isGhostModeActive() && ghost.isSendReadMessagePackets()
                && !AyuGhostPreferences.shouldBlockWhenGlobalEnabled(
                        AyuGhostPreferences.getReadException(dialogId));
    }

    private static boolean isForeground() {
        return !ApplicationLoader.mainInterfacePaused && ApplicationLoader.isScreenOn
                && !SharedConfig.appLocked && !SharedConfig.isWaitingForPasscodeEnter;
    }

    private static boolean isMode(int mode) {
        return mode == MODE_INHERIT || mode == MODE_NEVER || mode == MODE_READ_ALL;
    }

    private static boolean isCloudDialogId(long dialogId) {
        return dialogId != 0 && dialogId != Long.MIN_VALUE
                && !DialogObject.isEncryptedDialog(dialogId) && !DialogObject.isFolderDialogId(dialogId);
    }

    private static boolean isUiThread() {
        return Looper.myLooper() == Looper.getMainLooper();
    }

    private static boolean canWrite(int account, long expectedOwnerId) {
        return isUiThread() && UserConfig.selectedAccount == account
                && isCurrentOwner(account, expectedOwnerId);
    }

    private static SharedPreferences preferences(int account, long expectedOwnerId) {
        if (!isCurrentOwner(account, expectedOwnerId) || ApplicationLoader.applicationContext == null) {
            return null;
        }
        // Account slots can be reused after logout. Never expose the previous owner's rules to a
        // different owner, and retain the sign of dialog IDs to distinguish users from groups.
        return ApplicationLoader.applicationContext.getSharedPreferences(
                "hihigram_autoread_" + account + "_" + expectedOwnerId, Context.MODE_PRIVATE);
    }
}
