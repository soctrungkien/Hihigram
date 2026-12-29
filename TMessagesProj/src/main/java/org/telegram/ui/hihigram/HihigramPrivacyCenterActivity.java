package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import android.os.Bundle;
import android.widget.Toast;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.HihigramBiometricGate;
import org.telegram.messenger.hihigram.HihigramPrivacyCenter;
import org.telegram.messenger.hihigram.HihigramScreenPrivacy;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.PasscodeActivity;

import java.util.LinkedHashSet;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;
import tw.nekomimi.nekogram.settings.HihigramSecurityActivity;
import tw.nekomimi.nekogram.settings.NekoPasscodeSettingsActivity;

/** P0-7 Privacy & Lock Center. */
public class HihigramPrivacyCenterActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return getString(R.string.HihigramPrivacyCenterTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        final int hiddenCount = HihigramPrivacyCenter.getHiddenChats().size();
        final int lockedCount = HihigramPrivacyCenter.getLockedChats().size();
        final boolean biometricAvailable = HihigramBiometricGate.isAvailable(ApplicationLoader.applicationContext);

        page.info(getString(R.string.HihigramPrivacyCenterInfo));

        page.header(getString(R.string.HihigramPrivacyCenterScreenHeader));
        page.toggle(HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED,
                getString(R.string.HihigramPrivacyCenterScreenEnabled),
                getString(R.string.HihigramPrivacyCenterScreenEnabledAbout), false);
        page.toggle(HihigramFeatureKeys.SCREEN_PRIVACY_ALL,
                getString(R.string.HihigramPrivacyCenterScreenAll),
                getString(R.string.HihigramPrivacyCenterScreenAllAbout), false);
        page.toggle(HihigramFeatureKeys.SCREEN_PRIVACY_CHATS,
                getString(R.string.HihigramPrivacyCenterScreenChats),
                getString(R.string.HihigramPrivacyCenterScreenChatsAbout), false);
        page.toggle(HihigramFeatureKeys.SCREEN_PRIVACY_SETTINGS,
                getString(R.string.HihigramPrivacyCenterScreenSettings),
                getString(R.string.HihigramPrivacyCenterScreenSettingsAbout), false);
        page.toggle(HihigramFeatureKeys.SCREEN_PRIVACY_MEDIA,
                getString(R.string.HihigramPrivacyCenterScreenMedia),
                getString(R.string.HihigramPrivacyCenterScreenMediaAbout), false);
        page.info(getString(R.string.HihigramPrivacyCenterScreenInfo));

        page.header(getString(R.string.HihigramPrivacyCenterChatsHeader));
        page.info(LocaleController.formatString(R.string.HihigramPrivacyCenterChatsInfo, hiddenCount, lockedCount));
        page.action(getString(R.string.HihigramPrivacyCenterHideChat),
                getString(R.string.HihigramPrivacyCenterPickHide), R.drawable.msg_secret,
                a -> selectChat(false));
        page.action(getString(R.string.HihigramPrivacyCenterLockChat),
                getString(R.string.HihigramPrivacyCenterPickLock), R.drawable.msg_permissions,
                a -> selectChat(true));
        page.action(getString(R.string.HihigramPrivacyCenterListsStatus),
                getString(R.string.HihigramPrivacyCenterListsStatusAbout), R.drawable.msg_info,
                a -> showListsStatus());
        page.toggle(HihigramFeatureKeys.HIDE_ARCHIVE_FROM_CHATS,
                getString(R.string.HihigramPrivacyCenterHideArchive),
                getString(R.string.HihigramPrivacyCenterHideArchiveAbout), false);
        page.action(getString(R.string.HihigramPrivacyCenterClearHidden),
                getString(R.string.HihigramPrivacyCenterClearHiddenAbout), R.drawable.msg_delete, a -> {
                    HihigramPrivacyCenter.clearHiddenChats();
                    refresh();
                    notifyDialogsChanged();
                    toast(getString(R.string.HihigramPrivacyCenterCleared));
                });
        page.action(getString(R.string.HihigramPrivacyCenterClearLocked),
                getString(R.string.HihigramPrivacyCenterClearLockedAbout), R.drawable.msg_delete, a -> {
                    HihigramPrivacyCenter.clearLockedChats();
                    refresh();
                    notifyDialogsChanged();
                    toast(getString(R.string.HihigramPrivacyCenterCleared));
                });
        page.action(getString(R.string.HihigramPrivacyCenterClearChatLists),
                getString(R.string.HihigramPrivacyCenterClearChatListsAbout), R.drawable.msg_delete, a -> {
                    HihigramPrivacyCenter.setHiddenChats(new LinkedHashSet<>());
                    HihigramPrivacyCenter.setLockedChats(new LinkedHashSet<>());
                    refresh();
                    notifyDialogsChanged();
                    toast(getString(R.string.HihigramPrivacyCenterCleared));
                });

        page.header(getString(R.string.HihigramPrivacyCenterBiometricHeader));
        page.info(getString(biometricAvailable
                ? R.string.HihigramPrivacyCenterBiometricAvailable
                : R.string.HihigramPrivacyCenterBiometricUnavailable));
        page.toggle(HihigramFeatureKeys.BIOMETRIC_GATE_ENABLED,
                getString(R.string.HihigramPrivacyCenterBiometricEnabled),
                getString(R.string.HihigramPrivacyCenterBiometricEnabledAbout), false);
        page.toggle(HihigramFeatureKeys.BIOMETRIC_FOR_SETTINGS,
                getString(R.string.HihigramPrivacyCenterBiometricSettings), false);
        page.toggle(HihigramFeatureKeys.BIOMETRIC_FOR_ARCHIVE,
                getString(R.string.HihigramPrivacyCenterBiometricArchive), false);
        page.toggle(HihigramFeatureKeys.BIOMETRIC_FOR_SECRET_CHATS,
                getString(R.string.HihigramPrivacyCenterBiometricSecret), false);
        page.toggle(HihigramFeatureKeys.BIOMETRIC_FOR_CALLS_LOG,
                getString(R.string.HihigramPrivacyCenterBiometricCalls), false);
        page.action(getString(R.string.HihigramPrivacyCenterOpenSecurity),
                getString(R.string.HihigramPrivacyCenterOpenSecurityAbout), R.drawable.msg_secret,
                a -> a.presentFragment(new HihigramSecurityActivity(UserConfig.selectedAccount)));
        page.action(getString(R.string.HihigramPrivacyCenterOpenPasscode),
                getString(R.string.HihigramPrivacyCenterOpenPasscodeAbout), R.drawable.msg_permissions,
                a -> a.presentFragment(new NekoPasscodeSettingsActivity()));
        page.action(getString(R.string.HihigramPrivacyCenterOpenPasscodeGate),
                getString(R.string.HihigramPrivacyCenterOpenPasscodeGateAbout), R.drawable.msg_permissions,
                a -> a.presentFragment(PasscodeActivity.determineOpenFragment()));

        page.header(getString(R.string.HihigramPrivacyCenterExtraHeader));
        page.toggle(HihigramFeatureKeys.FORCE_HIDE_LOCK_SCREEN_POPUP,
                getString(R.string.HihigramPrivacyCenterHideLockPopup),
                getString(R.string.HihigramPrivacyCenterHideLockPopupAbout), false);
        page.toggle(HihigramFeatureKeys.ASK_PIN_BEFORE_DELETE,
                getString(R.string.HihigramPrivacyCenterPinDelete),
                getString(R.string.HihigramPrivacyCenterPinDeleteAbout), false);
        page.info(getString(R.string.HihigramPrivacyCenterFooter));
    }

    @Override
    protected void onPreferenceChanged(String key) {
        if (HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_ALL.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_CHATS.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_SETTINGS.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_MEDIA.equals(key)) {
            HihigramScreenPrivacy.applyFor(getParentActivity(), HihigramScreenPrivacy.CATEGORY_SETTINGS);
        }
        if (HihigramFeatureKeys.HIDE_ARCHIVE_FROM_CHATS.equals(key)
                || HihigramFeatureKeys.HIDDEN_CHATS.equals(key)
                || HihigramFeatureKeys.LOCKED_CHATS.equals(key)) {
            notifyDialogsChanged();
        }
    }

    private void notifyDialogsChanged() {
        if (getNotificationCenter() != null) {
            getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
        }
    }

    private void showListsStatus() {
        if (getParentActivity() == null) {
            return;
        }
        int hidden = HihigramPrivacyCenter.getHiddenChats().size();
        int locked = HihigramPrivacyCenter.getLockedChats().size();
        AlertDialog dialog = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(getString(R.string.HihigramPrivacyCenterListsStatus))
                .setMessage(LocaleController.formatString(R.string.HihigramPrivacyCenterListsInfo, hidden, locked))
                .setPositiveButton(getString(R.string.OK), null)
                .create();
        showDialog(dialog);
    }

    private void toast(String text) {
        if (getParentActivity() != null) {
            Toast.makeText(getParentActivity(), text, Toast.LENGTH_SHORT).show();
        }
    }

    private void selectChat(boolean lock) {
        if (getParentActivity() == null) {
            return;
        }
        final int account = getCurrentAccount();
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putBoolean("checkCanWrite", false);
        args.putBoolean("canSelectTopics", false);
        args.putBoolean("allowSwitchAccount", false);
        args.putBoolean("allowGlobalSearch", false);
        DialogsActivity picker = new DialogsActivity(args) {
            @Override
            public boolean presentFragment(BaseFragment fragment, boolean removeLast) {
                fragment.setCurrentAccount(account);
                Bundle childArgs = fragment.getArguments();
                if (childArgs != null) {
                    childArgs.putBoolean("canSelectTopics", false);
                    childArgs.putBoolean("allowSwitchAccount", false);
                    childArgs.putBoolean("allowGlobalSearch", false);
                }
                return super.presentFragment(fragment, removeLast);
            }
        };
        picker.setCurrentAccount(account);
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
            if (fragment.getCurrentAccount() != account || dids == null || dids.isEmpty()) {
                fragment.finishFragment();
                return true;
            }
            long dialogId = dids.get(0).dialogId;
            if (dialogId == 0 || DialogObject.isFolderDialogId(dialogId)) {
                fragment.finishFragment();
                return true;
            }
            boolean added = lock
                    ? HihigramPrivacyCenter.toggleLockedChat(account, dialogId)
                    : HihigramPrivacyCenter.toggleHiddenChat(account, dialogId);
            toast(getString(added ? R.string.HihigramPrivacyCenterChatAdded : R.string.HihigramPrivacyCenterChatRemoved));
            notifyDialogsChanged();
            HihigramPrivacyCenterActivity.this.refresh();
            fragment.finishFragment();
            return true;
        });
        presentFragment(picker);
    }
}
