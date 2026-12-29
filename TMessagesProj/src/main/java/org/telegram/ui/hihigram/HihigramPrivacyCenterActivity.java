package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import android.os.Bundle;
import android.text.TextUtils;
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
import org.telegram.messenger.hihigram.HihigramUnifiedPrivacy;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.PasscodeActivity;

import java.util.LinkedHashSet;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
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
        page.action(getString(R.string.HihigramPrivacyCenterHideChat), getString(R.string.HihigramPrivacyCenterPickHide), a -> selectChat(false));
        page.action(getString(R.string.HihigramPrivacyCenterLockChat), getString(R.string.HihigramPrivacyCenterPickLock), a -> selectChat(true));
        page.action(getString(R.string.HihigramPrivacyCenterListsStatus), getString(R.string.HihigramPrivacyCenterListsStatusAbout), a -> showListsStatus());
        page.toggle(HihigramFeatureKeys.HIDE_ARCHIVE_FROM_CHATS,
                getString(R.string.HihigramPrivacyCenterHideArchive),
                getString(R.string.HihigramPrivacyCenterHideArchiveAbout), false);
        page.action(getString(R.string.HihigramPrivacyCenterClearHidden), getString(R.string.HihigramPrivacyCenterClearHiddenAbout), a -> {
                    HihigramPrivacyCenter.clearHiddenChats();
                    refresh();
                    notifyDialogsChanged();
                    toast(getString(R.string.HihigramPrivacyCenterCleared));
                });
        page.action(getString(R.string.HihigramPrivacyCenterClearLocked), getString(R.string.HihigramPrivacyCenterClearLockedAbout), a -> {
                    HihigramPrivacyCenter.clearLockedChats();
                    refresh();
                    notifyDialogsChanged();
                    toast(getString(R.string.HihigramPrivacyCenterCleared));
                });
        page.action(getString(R.string.HihigramPrivacyCenterClearChatLists), getString(R.string.HihigramPrivacyCenterClearChatListsAbout), a -> {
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
        page.action(getString(R.string.HihigramPrivacyCenterOpenSecurity), getString(R.string.HihigramPrivacyCenterOpenSecurityAbout), a -> a.presentFragment(new HihigramSecurityActivity(UserConfig.selectedAccount)));
        page.action(getString(R.string.HihigramPrivacyCenterOpenPasscode), getString(R.string.HihigramPrivacyCenterOpenPasscodeAbout), a -> a.presentFragment(new NekoPasscodeSettingsActivity()));
        page.action(getString(R.string.HihigramPrivacyCenterOpenPasscodeGate), getString(R.string.HihigramPrivacyCenterOpenPasscodeGateAbout), a -> a.presentFragment(PasscodeActivity.determineOpenFragment()));

        page.header(getString(R.string.HihigramPrivacyCenterPresetHeader));
        page.info(LocaleController.formatString(R.string.HihigramPrivacyCenterPresetStatus,
                HihigramUnifiedPrivacy.getPreset(), HihigramUnifiedPrivacy.statusSummary()));
        page.choice(HihigramFeatureKeys.PRIVACY_PRESET,
                getString(R.string.HihigramPrivacyCenterPresetChoice),
                getString(R.string.HihigramPrivacyCenterPresetChoiceAbout),
                new String[]{
                        getString(R.string.HihigramPrivacyCenterPresetBalanced),
                        getString(R.string.HihigramPrivacyCenterPresetMaximum),
                        getString(R.string.HihigramPrivacyCenterPresetCustom)
                },
                new String[]{HihigramUnifiedPrivacy.PRESET_BALANCED,
                        HihigramUnifiedPrivacy.PRESET_MAXIMUM,
                        HihigramUnifiedPrivacy.PRESET_CUSTOM},
                HihigramUnifiedPrivacy.PRESET_CUSTOM);
        page.action(getString(R.string.HihigramPrivacyCenterPresetBalanced), getString(R.string.HihigramPrivacyCenterPresetBalancedAbout), a -> {
                    HihigramUnifiedPrivacy.applyBalanced();
                    HihigramUnifiedPrivacy.applyGhostLink();
                    HihigramScreenPrivacy.applyFor(getParentActivity(), HihigramScreenPrivacy.CATEGORY_SETTINGS);
                    a.rebuild();
                    toast(R.string.HihigramPrivacyCenterPresetApplied);
                });
        page.action(getString(R.string.HihigramPrivacyCenterPresetMaximum), getString(R.string.HihigramPrivacyCenterPresetMaximumAbout), a -> {
                    HihigramUnifiedPrivacy.applyMaximum();
                    HihigramUnifiedPrivacy.applyGhostLink();
                    HihigramScreenPrivacy.applyFor(getParentActivity(), HihigramScreenPrivacy.CATEGORY_SETTINGS);
                    a.rebuild();
                    toast(R.string.HihigramPrivacyCenterPresetApplied);
                });
        page.toggle(HihigramFeatureKeys.PRIVACY_BIOMETRIC_UNLOCK,
                getString(R.string.HihigramPrivacyCenterBiometricUnlock),
                getString(R.string.HihigramPrivacyCenterBiometricUnlockAbout), false);
        page.toggle(HihigramFeatureKeys.PRIVACY_PASSPHRASE_VAULT,
                getString(R.string.HihigramPrivacyCenterPassphraseVault),
                getString(R.string.HihigramPrivacyCenterPassphraseVaultAbout), false);
        page.toggle(HihigramFeatureKeys.PRIVACY_PORTABLE_BACKUP,
                getString(R.string.HihigramPrivacyCenterPortableBackup),
                getString(R.string.HihigramPrivacyCenterPortableBackupAbout), true);
        page.toggle(HihigramFeatureKeys.PRIVACY_GHOST_LINK,
                getString(R.string.HihigramPrivacyCenterGhostLink),
                getString(R.string.HihigramPrivacyCenterGhostLinkAbout), false);
        page.toggle(HihigramFeatureKeys.PRIVACY_SCREENSHOT_GUARD,
                getString(R.string.HihigramPrivacyCenterScreenshotGuard),
                getString(R.string.HihigramPrivacyCenterScreenshotGuardAbout), false);
        page.numeric(HihigramFeatureKeys.PRIVACY_APP_LOCK_TIMEOUT,
                getString(R.string.HihigramPrivacyCenterAppLockTimeout),
                getString(R.string.HihigramPrivacyCenterAppLockTimeoutAbout), "5");
        page.action(getString(R.string.HihigramPrivacyCenterPortableExport), getString(R.string.HihigramPrivacyCenterPortableExportAbout), a -> promptText(getString(R.string.HihigramPrivacyCenterPortableExport),
                        HihigramPrefs.getString(HihigramFeatureKeys.BACKUP_HUB_PASSPHRASE, ""),
                        false, value -> {
                            String pass = value == null ? "" : value.trim();
                            if (pass.length() < 4) {
                                toast(R.string.HihigramPrivacyCenterPortablePassShort);
                                return;
                            }
                            String payload = HihigramUnifiedPrivacy.exportPortableBackup(pass);
                            if (TextUtils.isEmpty(payload)) {
                                toast(R.string.HihigramPrivacyCenterPortableExportFailed);
                                return;
                            }
                            android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                                    getParentActivity().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                            if (clipboard != null) {
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("backup", payload));
                            }
                            toast(R.string.HihigramPrivacyCenterPortableExported);
                        }));
        page.action(getString(R.string.HihigramPrivacyCenterPortableImport), getString(R.string.HihigramPrivacyCenterPortableImportAbout), a -> {
                    android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                            getParentActivity().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    String initial = "";
                    if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClip() != null
                            && clipboard.getPrimaryClip().getItemCount() > 0) {
                        CharSequence text = clipboard.getPrimaryClip().getItemAt(0).coerceToText(getParentActivity());
                        initial = text == null ? "" : text.toString();
                    }
                    final String payload = initial;
                    promptText(getString(R.string.HihigramPrivacyCenterPortableImport), payload, true, value -> {
                        promptText(getString(R.string.HihigramPrivacyCenterPortableImport),
                                HihigramPrefs.getString(HihigramFeatureKeys.BACKUP_HUB_PASSPHRASE, ""),
                                false, pass -> {
                                    boolean ok = HihigramUnifiedPrivacy.importPortableBackup(
                                            value == null ? "" : value.trim(),
                                            pass == null ? "" : pass.trim());
                                    a.rebuild();
                                    toast(ok ? R.string.HihigramPrivacyCenterPortableImported
                                            : R.string.HihigramPrivacyCenterPortableImportFailed);
                                });
                    });
                });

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
        if (HihigramFeatureKeys.PRIVACY_PRESET.equals(key)) {
            String preset = HihigramUnifiedPrivacy.getPreset();
            if (HihigramUnifiedPrivacy.PRESET_BALANCED.equals(preset)) {
                HihigramUnifiedPrivacy.applyBalanced();
                HihigramUnifiedPrivacy.applyGhostLink();
                HihigramScreenPrivacy.applyFor(getParentActivity(), HihigramScreenPrivacy.CATEGORY_SETTINGS);
            } else if (HihigramUnifiedPrivacy.PRESET_MAXIMUM.equals(preset)) {
                HihigramUnifiedPrivacy.applyMaximum();
                HihigramUnifiedPrivacy.applyGhostLink();
                HihigramScreenPrivacy.applyFor(getParentActivity(), HihigramScreenPrivacy.CATEGORY_SETTINGS);
            }
            rebuild();
            return;
        }
        if (HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_ALL.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_CHATS.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_SETTINGS.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_MEDIA.equals(key)) {
            HihigramScreenPrivacy.applyFor(getParentActivity(), HihigramScreenPrivacy.CATEGORY_SETTINGS);
        }
        if (HihigramFeatureKeys.PRIVACY_GHOST_LINK.equals(key)) {
            HihigramUnifiedPrivacy.applyGhostLink();
        }
        if (HihigramFeatureKeys.PRIVACY_SCREENSHOT_GUARD.equals(key)
                || HihigramFeatureKeys.SCREEN_PRIVACY_ALL.equals(key)) {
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
