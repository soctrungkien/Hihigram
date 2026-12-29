package org.telegram.ui.hihigram;

import android.content.ClipboardManager;
import android.content.Context;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.HihigramChatExporter;
import org.telegram.messenger.hihigram.HihigramSyncBackup;
import org.telegram.messenger.hihigram.HihigramUnifiedPrivacy;
import org.telegram.messenger.hihigram.HihigramVault;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-10 backup hub: settings snapshots, portable vault, local chat export. */
public class HihigramBackupHubActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramBackupHubTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        long lastAt = HihigramPrefs.getLong(HihigramFeatureKeys.BACKUP_HUB_LAST_AT, 0);
        String lastText = lastAt <= 0 ? LocaleController.getString(R.string.HihigramSyncHubNever)
                : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                .format(new java.util.Date(lastAt));
        page.info(LocaleController.getString(R.string.HihigramBackupHubInfo));
        page.info(LocaleController.formatString(R.string.HihigramBackupHubLast, lastText));

        page.header(LocaleController.getString(R.string.HihigramBackupHubTransportHeader));
        page.choice(HihigramFeatureKeys.BACKUP_HUB_PROVIDER,
                LocaleController.getString(R.string.HihigramSyncHubProvider),
                LocaleController.getString(R.string.HihigramSyncHubProviderAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramSyncHubProviderCloud),
                        LocaleController.getString(R.string.HihigramSyncHubProviderWebdav),
                        LocaleController.getString(R.string.HihigramSyncHubProviderSelfhost)
                },
                new String[]{HihigramSyncBackup.PROVIDER_CLOUD,
                        HihigramSyncBackup.PROVIDER_WEBDAV, HihigramSyncBackup.PROVIDER_SELFHOST},
                HihigramSyncBackup.PROVIDER_CLOUD);
        page.text(HihigramFeatureKeys.BACKUP_HUB_WEBDAV_URL,
                LocaleController.getString(R.string.HihigramBackupHubWebdavUrl),
                LocaleController.getString(R.string.HihigramBackupHubWebdavUrlAbout), "");
        page.text(HihigramFeatureKeys.BACKUP_HUB_WEBDAV_USER,
                LocaleController.getString(R.string.HihigramBackupHubWebdavUser),
                LocaleController.getString(R.string.HihigramBackupHubWebdavUserAbout), "");
        page.text(HihigramFeatureKeys.BACKUP_HUB_WEBDAV_PASS,
                LocaleController.getString(R.string.HihigramBackupHubWebdavPass),
                LocaleController.getString(R.string.HihigramBackupHubWebdavPassAbout), "");
        page.text(HihigramFeatureKeys.BACKUP_HUB_SELFHOST_URL,
                LocaleController.getString(R.string.HihigramBackupHubSelfhostUrl),
                LocaleController.getString(R.string.HihigramBackupHubSelfhostUrlAbout), "");
        page.text(HihigramFeatureKeys.BACKUP_HUB_API_KEY,
                LocaleController.getString(R.string.HihigramBackupHubApiKey),
                LocaleController.getString(R.string.HihigramBackupHubApiKeyAbout), "");
        page.choice(HihigramFeatureKeys.BACKUP_HUB_EXPORT_FORMAT,
                LocaleController.getString(R.string.HihigramBackupHubExportFormat),
                LocaleController.getString(R.string.HihigramBackupHubExportFormatAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramBackupHubExportFormatJson),
                        LocaleController.getString(R.string.HihigramBackupHubExportFormatEncrypted)
                },
                new String[]{"json", "encrypted"}, "json");
        page.toggle(HihigramFeatureKeys.BACKUP_HUB_ENCRYPT,
                LocaleController.getString(R.string.HihigramSyncHubEncrypt),
                LocaleController.getString(R.string.HihigramSyncHubEncryptAbout), false);
        page.text(HihigramFeatureKeys.BACKUP_HUB_PASSPHRASE,
                LocaleController.getString(R.string.HihigramSyncHubPassphrase),
                LocaleController.getString(R.string.HihigramSyncHubPassphraseAbout), "");
        page.numeric(HihigramFeatureKeys.BACKUP_HUB_AUTO_INTERVAL,
                LocaleController.getString(R.string.HihigramBackupHubInterval),
                LocaleController.getString(R.string.HihigramBackupHubIntervalAbout), "24");

        page.header(LocaleController.getString(R.string.HihigramBackupHubSnapshotHeader));
        page.action(LocaleController.getString(R.string.HihigramBackupHubCreateSnapshot), LocaleController.getString(R.string.HihigramBackupHubCreateSnapshotAbout), a -> {
                    String payload = HihigramSyncBackup.createSnapshot("backup-hub");
                    rebuild();
                    toast(!payload.isEmpty() ? R.string.HihigramBackupHubSnapshotDone
                            : R.string.HihigramBackupHubSnapshotFailed);
                });
        page.action(LocaleController.getString(R.string.HihigramBackupHubRestoreSnapshot), LocaleController.getString(R.string.HihigramBackupHubRestoreSnapshotAbout), a -> {
                    boolean ok = HihigramSyncBackup.restoreLatestSnapshot();
                    toast(ok ? R.string.HihigramBackupHubRestoreDone : R.string.HihigramBackupHubRestoreFailed);
                });

        page.header(LocaleController.getString(R.string.HihigramBackupHubPortableHeader));
        page.action(LocaleController.getString(R.string.HihigramBackupHubExportPortable), LocaleController.getString(R.string.HihigramBackupHubExportPortableAbout), a -> exportPortable());
        page.action(LocaleController.getString(R.string.HihigramBackupHubImportPortable), LocaleController.getString(R.string.HihigramBackupHubImportPortableAbout), a -> importPortable());

        page.header(LocaleController.getString(R.string.HihigramBackupHubChatHeader));
        page.choice(HihigramFeatureKeys.BACKUP_CHAT_EXPORT_FORMAT,
                LocaleController.getString(R.string.HihigramBackupHubChatFormat),
                LocaleController.getString(R.string.HihigramBackupHubChatFormatAbout),
                new String[]{"TXT", "PDF"}, new String[]{HihigramChatExporter.FORMAT_TXT,
                        HihigramChatExporter.FORMAT_PDF}, HihigramChatExporter.FORMAT_TXT);
        page.action(LocaleController.getString(R.string.HihigramBackupHubExportChatCache), LocaleController.getString(R.string.HihigramBackupHubExportChatCacheAbout), a -> exportChatCache());

        page.header(LocaleController.getString(R.string.HihigramBackupHubManualHeader));
        page.action(LocaleController.getString(R.string.HihigramBackupHubExportSettings), LocaleController.getString(R.string.HihigramBackupHubExportSettingsAbout), a -> {
                    try {
                        String json = tw.nekomimi.nekogram.helpers.SettingsBackupHelper
                                .backupSettingsJson(false, 2, true);
                        AndroidUtilities.addToClipboard(json);
                        toast(R.string.HihigramBackupHubSettingsCopied);
                    } catch (Throwable t) {
                        showMessage(LocaleController.getString(R.string.HihigramBackupHubExportSettings),
                                t.getMessage() == null ? t.toString() : t.getMessage());
                    }
                });
        page.action(LocaleController.getString(R.string.HihigramBackupHubImportSettings), LocaleController.getString(R.string.HihigramBackupHubImportSettingsAbout), a -> promptText(getString(R.string.HihigramBackupHubImportSettings), clipboardText(), true, value -> {
                    try {
                        tw.nekomimi.nekogram.helpers.SettingsBackupHelper.importSettings(
                                tw.nekomimi.nekogram.utils.GsonUtil.toJsonObject(value.trim()));
                        toast(R.string.HihigramBackupHubSettingsImported);
                    } catch (Throwable t) {
                        toast(t.getMessage() == null ? t.toString() : t.getMessage());
                    }
                }));
    }

    private String clip() {
        if (getParentActivity() == null) {
            return "";
        }
        ClipboardManager clipboard = (ClipboardManager) getParentActivity()
                .getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip() || clipboard.getPrimaryClip() == null
                || clipboard.getPrimaryClip().getItemCount() == 0) {
            return "";
        }
        CharSequence text = clipboard.getPrimaryClip().getItemAt(0).coerceToText(getParentActivity());
        return text == null ? "" : text.toString();
    }

    private void exportPortable() {
        String passphrase = HihigramPrefs.getString(HihigramFeatureKeys.BACKUP_HUB_PASSPHRASE, "");
        promptText(getString(R.string.HihigramBackupHubPassphrasePrompt), passphrase, false, value -> {
            String pass = value == null ? "" : value.trim();
            if (pass.length() < 4) {
                toast(R.string.HihigramBackupHubPassphraseTooShort);
                return;
            }
            HihigramPrefs.setString(HihigramFeatureKeys.BACKUP_HUB_PASSPHRASE, pass);
            String payload = HihigramUnifiedPrivacy.exportPortableBackup(pass);
            if (TextUtils.isEmpty(payload)) {
                toast(R.string.HihigramBackupHubPortableExportFailed);
                return;
            }
            AndroidUtilities.addToClipboard(payload);
            toast(R.string.HihigramBackupHubPortableExported);
        });
    }

    private void importPortable() {
        String initial = clip();
        promptText(getString(R.string.HihigramBackupHubImportPortablePayload), initial, true, payload -> {
            if (TextUtils.isEmpty(payload) || payload.trim().isEmpty()) {
                toast(R.string.HihigramBackupHubPortableImportFailed);
                return;
            }
            promptText(getString(R.string.HihigramBackupHubPassphrasePrompt),
                    HihigramPrefs.getString(HihigramFeatureKeys.BACKUP_HUB_PASSPHRASE, ""), false, pass -> {
                        String passphrase = pass == null ? "" : pass.trim();
                        boolean ok = HihigramUnifiedPrivacy.importPortableBackup(payload.trim(), passphrase)
                                || HihigramVault.importPortable(payload.trim(), passphrase);
                        toast(ok ? R.string.HihigramBackupHubPortableImported
                                : R.string.HihigramBackupHubPortableImportFailed);
                    });
        });
    }

    private void exportChatCache() {
        String format = HihigramPrefs.getString(HihigramFeatureKeys.BACKUP_CHAT_EXPORT_FORMAT,
                HihigramChatExporter.FORMAT_TXT);
        String path = HihigramChatExporter.exportLoadedCache(UserConfig.selectedAccount, format);
        if (TextUtils.isEmpty(path)) {
            showMessage(LocaleController.getString(R.string.HihigramBackupHubExportChatCache),
                    LocaleController.getString(R.string.HihigramBackupHubChatCacheEmpty));
            return;
        }
        showMessage(LocaleController.getString(R.string.HihigramBackupHubExportChatCache), path);
    }

    private String clipboardText() {
        return clip();
    }
}
