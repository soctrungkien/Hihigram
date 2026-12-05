package tw.nekomimi.nekogram.helpers;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.ProfileActivity;

import xyz.nextalone.nagram.NaConfig;

/** One instance per chat/profile fragment. Uses only Telegram's cached authoritative flags. */
public final class HihigramScamWarning {
    private boolean shown;
    private Runnable pending;

    /** Call on resume/fully-visible and after peer data updates; safe to call more than once. */
    public void check(BaseFragment fragment, long dialogId) {
        cancel();
        if (shown || !NaConfig.INSTANCE.getScamWarning().Bool() || fragment == null
                || fragment.isFinished || fragment.isPaused() || !isCurrentPeer(fragment, dialogId)) {
            return;
        }
        final int account = fragment.getCurrentAccount();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || UserConfig.selectedAccount != account) {
            return;
        }
        UserConfig config = UserConfig.getInstance(account);
        final long owner = config.getClientUserId();
        if (!config.isClientActivated() || owner <= 0 || flags(account, dialogId) == 0) {
            return;
        }
        pending = () -> {
            pending = null;
            if (shown || !NaConfig.INSTANCE.getScamWarning().Bool() || !canShow(fragment, account, owner, dialogId)) {
                return;
            }
            int flags = flags(account, dialogId);
            if (flags == 0) {
                return;
            }
            int reason = flags == 3 ? R.string.HihigramScamWarningBoth
                    : flags == 1 ? R.string.HihigramScamWarningScam : R.string.HihigramScamWarningFake;
            Dialog dialog = new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                    .setTitle(LocaleController.getString(R.string.HihigramScamWarningTitle))
                    .setMessage(LocaleController.getString(reason) + "\n\n" + LocaleController.getString(R.string.HihigramScamWarningAdvice))
                    .setPositiveButton(LocaleController.getString(R.string.OK), null)
                    .create();
            // Revalidate at the window-opening boundary, not only when the delayed task starts.
            if (canShow(fragment, account, owner, dialogId)) {
                shown = fragment.showDialog(dialog) != null;
            }
        };
        // Avoid opening a window in onResume before the fragment's opening transition finishes.
        AndroidUtilities.runOnUIThread(pending, 350);
    }

    /** Call on pause and destroy to release pending callbacks. Does not reset the session guard. */
    public void cancel() {
        if (pending != null) {
            AndroidUtilities.cancelRunOnUIThread(pending);
            pending = null;
        }
    }

    private boolean canShow(BaseFragment fragment, int account, long owner, long dialogId) {
        if (fragment == null || owner <= 0 || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT
                || fragment.getCurrentAccount() != account || UserConfig.selectedAccount != account
                || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter
                || ApplicationLoader.mainInterfacePaused || !ApplicationLoader.isScreenOn
                || !isCurrentPeer(fragment, dialogId) || !LaunchActivity.isHihigramActiveFragment(fragment)) {
            return false;
        }
        UserConfig config = UserConfig.getInstance(account);
        if (!config.isClientActivated() || config.getClientUserId() != owner) {
            return false;
        }
        Activity activity = fragment.getParentActivity();
        View view = fragment.getFragmentView();
        // Warnings are not confirmation callbacks: they must own the currently focused window.
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || !activity.hasWindowFocus() || view == null || !view.isAttachedToWindow()
                || !view.isShown() || view.getWindowVisibility() != View.VISIBLE || !view.hasWindowFocus()) {
            return false;
        }
        Dialog dialog = fragment.getVisibleDialog();
        return (dialog == null || !dialog.isShowing()) && !BaseFragment.hasSheets(fragment) && !fragment.hasStoryViewer();
    }

    private boolean isCurrentPeer(BaseFragment fragment, long dialogId) {
        if (!DialogObject.isUserDialog(dialogId) && !DialogObject.isChatDialog(dialogId)) {
            return false;
        }
        if (fragment instanceof ChatActivity) {
            return ((ChatActivity) fragment).getDialogId() == dialogId;
        }
        if (fragment instanceof ProfileActivity) {
            ProfileActivity profile = (ProfileActivity) fragment;
            return !profile.myProfile && profile.getDialogId() == dialogId;
        }
        return false;
    }

    private int flags(int account, long dialogId) {
        boolean scam = false;
        boolean fake = false;
        if (DialogObject.isUserDialog(dialogId)) {
            TLRPC.User user = MessagesController.getInstance(account).getUser(dialogId);
            if (user != null && !user.self) {
                scam = user.scam;
                fake = user.fake;
            }
        } else if (DialogObject.isChatDialog(dialogId)) {
            TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-dialogId);
            if (chat != null) {
                scam = chat.scam;
                fake = chat.fake;
            }
        }
        // ApiBadge is a positive badge cache, not scam evidence. Never infer risk from it or fetch it.
        return (scam ? 1 : 0) | (fake ? 2 : 0);
    }
}
