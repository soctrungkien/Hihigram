package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.HihigramBiometricGate;
import org.telegram.messenger.hihigram.HihigramVault;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-3 encrypted local Vault settings. */
public class HihigramVaultActivity extends HihigramSettingsPageActivity {
    private boolean gateShown;

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramVaultTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramVaultInfo));
        page.toggle(HihigramFeatureKeys.VAULT_ENABLED,
                LocaleController.getString(R.string.HihigramVaultEnabled), false);
        page.toggle(HihigramFeatureKeys.VAULT_CAPTURE_DELETED,
                LocaleController.getString(R.string.HihigramVaultCaptureDeleted), true);
        page.toggle(HihigramFeatureKeys.VAULT_CAPTURE_EDITED,
                LocaleController.getString(R.string.HihigramVaultCaptureEdited), true);
        page.toggle(HihigramFeatureKeys.VAULT_CAPTURE_MEDIA,
                LocaleController.getString(R.string.HihigramVaultCaptureMedia), false);
        page.header(LocaleController.getString(R.string.HihigramVaultSecurityHeader));
        page.toggle(HihigramFeatureKeys.VAULT_LOCK_ON_OPEN,
                LocaleController.getString(R.string.HihigramVaultLockOnOpen), false);
        page.numeric(HihigramFeatureKeys.VAULT_AUTO_LOCK_MINUTES,
                LocaleController.getString(R.string.HihigramVaultAutoLock), "0-1440", "5");

        page.header(LocaleController.getString(R.string.HihigramVaultDataHeader));
        page.action(LocaleController.getString(R.string.HihigramVaultShowCount),
                LocaleController.getString(R.string.HihigramVaultShowCountAbout), R.drawable.msg_info, a -> {
                    int count = HihigramVault.count(UserConfig.selectedAccount);
                    toast(a, LocaleController.formatString(R.string.HihigramVaultCountResult, count));
                });
        page.action(LocaleController.getString(R.string.HihigramVaultCopyBackup),
                LocaleController.getString(R.string.HihigramVaultCopyBackupAbout), R.drawable.msg_share, a -> {
                    String backup = HihigramVault.exportBackup();
                    if (backup == null || backup.isEmpty()) {
                        toast(a, getString(R.string.HihigramVaultBackupEmpty));
                        return;
                    }
                    if (a.getParentActivity() != null) {
                        ClipboardManager clipboard = (ClipboardManager) a.getParentActivity().getSystemService(Context.CLIPBOARD_SERVICE);
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(ClipData.newPlainText("hihigram_vault", backup));
                        }
                    }
                    toast(a, getString(R.string.HihigramVaultBackupCopied));
                });
        page.action(LocaleController.getString(R.string.HihigramVaultClear),
                LocaleController.getString(R.string.HihigramVaultClearAbout), R.drawable.msg_delete, a -> {
                    HihigramVault.clearAll();
                    toast(a, getString(R.string.HihigramVaultCleared));
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!gateShown && HihigramVault.lockOnOpen() && getParentActivity() != null) {
            gateShown = true;
            HihigramBiometricGate.authenticate(getParentActivity(),
                    getString(R.string.HihigramVaultTitle),
                    getString(R.string.HihigramVaultLockPrompt),
                    () -> {
                    });
        }
    }

    private void toast(HihigramSettingsPageActivity activity, int res) {
        if (activity.getParentActivity() != null) {
            Toast.makeText(activity.getParentActivity(), res, Toast.LENGTH_SHORT).show();
        }
    }

    private void toast(HihigramSettingsPageActivity activity, String text) {
        if (activity.getParentActivity() != null) {
            Toast.makeText(activity.getParentActivity(), text, Toast.LENGTH_SHORT).show();
        }
    }
}
