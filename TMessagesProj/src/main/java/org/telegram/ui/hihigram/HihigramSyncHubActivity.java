package org.telegram.ui.hihigram;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import org.json.JSONArray;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.HihigramSyncBackup;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** New idea 6: Sync &amp; Backup Hub (WebDAV/self-host, versions, QR, read state). */
public class HihigramSyncHubActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramSyncHubTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        long lastAt = HihigramPrefs.getLong(HihigramFeatureKeys.SYNC_HUB_LAST_AT, 0);
        String lastText = lastAt <= 0 ? LocaleController.getString(R.string.HihigramSyncHubNever)
                : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                .format(new java.util.Date(lastAt));
        page.info(LocaleController.getString(R.string.HihigramSyncHubInfo));
        page.info(LocaleController.formatString(R.string.HihigramSyncHubStatus, lastText));

        page.header(LocaleController.getString(R.string.HihigramSyncHubProviderHeader));
        page.choice(HihigramFeatureKeys.SYNC_HUB_PROVIDER,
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
        page.text(HihigramFeatureKeys.SYNC_HUB_WEBDAV_URL,
                LocaleController.getString(R.string.HihigramSyncHubWebdavUrl), "", "");
        page.text(HihigramFeatureKeys.SYNC_HUB_WEBDAV_USER,
                LocaleController.getString(R.string.HihigramSyncHubWebdavUser), "", "");
        page.text(HihigramFeatureKeys.SYNC_HUB_WEBDAV_PASS,
                LocaleController.getString(R.string.HihigramSyncHubWebdavPass), "", "");
        page.text(HihigramFeatureKeys.SYNC_HUB_SELFHOST_URL,
                LocaleController.getString(R.string.HihigramSyncHubSelfhostUrl), "", "");
        page.text(HihigramFeatureKeys.SYNC_HUB_TOKEN,
                LocaleController.getString(R.string.HihigramSyncHubToken), "", "");
        page.toggle(HihigramFeatureKeys.SYNC_HUB_ENCRYPT,
                LocaleController.getString(R.string.HihigramSyncHubEncrypt),
                LocaleController.getString(R.string.HihigramSyncHubEncryptAbout), false);
        page.text(HihigramFeatureKeys.BACKUP_HUB_PASSPHRASE,
                LocaleController.getString(R.string.HihigramSyncHubPassphrase),
                LocaleController.getString(R.string.HihigramSyncHubPassphraseAbout), "");
        page.toggle(HihigramFeatureKeys.SYNC_HUB_VERSIONING,
                LocaleController.getString(R.string.HihigramSyncHubVersioning),
                LocaleController.getString(R.string.HihigramSyncHubVersioningAbout), true);
        page.toggle(HihigramFeatureKeys.SYNC_HUB_AUTO_BACKUP,
                LocaleController.getString(R.string.HihigramSyncHubAutoBackup),
                LocaleController.getString(R.string.HihigramSyncHubAutoBackupAbout), false);
        page.toggle(HihigramFeatureKeys.SYNC_HUB_READ_STATE,
                LocaleController.getString(R.string.HihigramSyncHubReadStateToggle),
                LocaleController.getString(R.string.HihigramSyncHubReadStateToggleAbout), false);

        page.header(LocaleController.getString(R.string.HihigramSyncHubVersionsHeader));
        page.action(LocaleController.getString(R.string.HihigramSyncHubSnapshot),
                LocaleController.getString(R.string.HihigramSyncHubSnapshotAbout), R.drawable.msg_saved,
                a -> {
                    String payload = HihigramSyncBackup.createSnapshot("manual");
                    rebuild();
                    toast(!payload.isEmpty() ? R.string.HihigramSyncHubSnapshotCreated
                            : R.string.HihigramSyncHubSnapshotFailed);
                });
        page.action(LocaleController.getString(R.string.HihigramSyncHubRestoreLatest),
                LocaleController.getString(R.string.HihigramSyncHubRestoreLatestAbout), R.drawable.msg_settings,
                a -> {
                    boolean ok = HihigramSyncBackup.restoreLatestSnapshot();
                    toast(ok ? R.string.HihigramSyncHubRestoreDone : R.string.HihigramSyncHubRestoreFailed);
                });
        page.action(LocaleController.getString(R.string.HihigramSyncHubVersions),
                LocaleController.getString(R.string.HihigramSyncHubVersionsAbout), R.drawable.msg_info,
                a -> showVersions());

        page.header(LocaleController.getString(R.string.HihigramSyncHubTransferHeader));
        page.action(LocaleController.getString(R.string.HihigramSyncHubUpload),
                LocaleController.getString(R.string.HihigramSyncHubUploadAbout), R.drawable.msg_share,
                a -> uploadBackup());
        page.action(LocaleController.getString(R.string.HihigramSyncHubDownload),
                LocaleController.getString(R.string.HihigramSyncHubDownloadAbout), R.drawable.msg_saved,
                a -> downloadBackup());
        page.action(LocaleController.getString(R.string.HihigramSyncHubExportReadState),
                LocaleController.getString(R.string.HihigramSyncHubExportReadStateAbout), R.drawable.msg_share,
                a -> {
                    String json = HihigramSyncBackup.exportReadState(UserConfig.selectedAccount);
                    if (json.isEmpty()) {
                        toast(R.string.HihigramSyncHubReadStateEmpty);
                    } else {
                        AndroidUtilities.addToClipboard(json);
                        toast(R.string.HihigramSyncHubReadStateExported);
                    }
                });
        page.action(LocaleController.getString(R.string.HihigramSyncHubImportReadState),
                LocaleController.getString(R.string.HihigramSyncHubImportReadStateAbout), R.drawable.msg_saved,
                a -> importReadState());

        page.header(LocaleController.getString(R.string.HihigramSyncHubQrHeader));
        page.action(LocaleController.getString(R.string.HihigramSyncHubQrShow),
                LocaleController.getString(R.string.HihigramSyncHubQrShowAbout), R.drawable.msg_qrcode,
                a -> {
                    String uri = HihigramSyncBackup.buildPairingUri();
                    HihigramPrefs.setString(HihigramFeatureKeys.SYNC_HUB_QR_PAIRING, uri);
                    AndroidUtilities.addToClipboard(uri);
                    showMessage(LocaleController.getString(R.string.HihigramSyncHubQrShow), uri);
                });
        page.action(LocaleController.getString(R.string.HihigramSyncHubQrImport),
                LocaleController.getString(R.string.HihigramSyncHubQrImportAbout), R.drawable.msg_settings,
                a -> {
                    String initial = clipboardText();
                    promptText(getString(R.string.HihigramSyncHubQrImport), initial, true, value -> {
                        boolean ok = HihigramSyncBackup.importPairingUri(value);
                        rebuild();
                        toast(ok ? R.string.HihigramSyncHubQrImported : R.string.HihigramSyncHubQrImportFailed);
                    });
                });
    }

    private String clipboardText() {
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

    private void showVersions() {
        JSONArray versions = HihigramSyncBackup.versions();
        if (versions.length() == 0) {
            showMessage(LocaleController.getString(R.string.HihigramSyncHubVersions),
                    LocaleController.getString(R.string.HihigramSyncHubVersionsEmpty));
            return;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < versions.length(); i++) {
            org.json.JSONObject entry = versions.optJSONObject(i);
            if (entry == null) {
                continue;
            }
            long at = entry.optLong("at", 0);
            builder.append('#').append(i).append(" · ").append(entry.optString("source", "?"))
                    .append(" · ").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                            .format(new java.util.Date(at))).append('\n');
        }
        promptText(getString(R.string.HihigramSyncHubVersions) + "\n" + builder.toString().trim(),
                "0", false, value -> {
                    int index;
                    try {
                        index = Integer.parseInt(value.trim());
                    } catch (Exception e) {
                        return;
                    }
                    boolean ok = HihigramSyncBackup.restoreVersion(index);
                    toast(ok ? R.string.HihigramSyncHubRestoreDone : R.string.HihigramSyncHubRestoreFailed);
                });
    }

    private void uploadBackup() {
        String payload = HihigramSyncBackup.createSnapshot("manual");
        if (payload.isEmpty()) {
            toast(R.string.HihigramSyncHubSnapshotFailed);
            return;
        }
        toast(R.string.HihigramSyncHubUploadStarted);
        Utilities.globalQueue.postRunnable(() -> {
            final String error = HihigramSyncBackup.upload(payload, "hihigram-settings.json");
            AndroidUtilities.runOnUIThread(() -> {
                if (getParentActivity() == null) {
                    return;
                }
                if (error == null) {
                    HihigramPrefs.setLong(HihigramFeatureKeys.SYNC_HUB_LAST_AT, System.currentTimeMillis());
                    rebuild();
                    toast(R.string.HihigramSyncHubUploadDone);
                } else {
                    showMessage(LocaleController.getString(R.string.HihigramSyncHubUpload), error);
                }
            });
        });
    }

    private void downloadBackup() {
        toast(R.string.HihigramSyncHubDownloadStarted);
        Utilities.globalQueue.postRunnable(() -> {
            final String error = HihigramSyncBackup.download("hihigram-settings.json");
            final boolean ok = error == null;
            final String payload = HihigramSyncBackup.getLastDownloaded();
            AndroidUtilities.runOnUIThread(() -> {
                if (getParentActivity() == null) {
                    return;
                }
                if (!ok) {
                    showMessage(LocaleController.getString(R.string.HihigramSyncHubDownload), error);
                    return;
                }
                boolean restored = HihigramSyncBackup.restorePayload(payload);
                toast(restored ? R.string.HihigramSyncHubDownloadDone
                        : R.string.HihigramSyncHubDownloadFailed);
            });
        });
    }

    private void importReadState() {
        String initial = clipboardText();
        promptText(getString(R.string.HihigramSyncHubImportReadState), initial, true, value -> {
            int applied = HihigramSyncBackup.importReadState(UserConfig.selectedAccount, value);
            toast(LocaleController.formatString(R.string.HihigramSyncHubReadStateImported, applied));
        });
    }
}
