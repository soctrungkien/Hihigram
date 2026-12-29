package org.telegram.ui.hihigram;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.hihigram.HihigramUtilityTools;
import org.telegram.ui.ActionBar.AlertDialog;

import java.util.ArrayList;
import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-11 utility tools: duplicate scan, download cleanup, batch leave and checks. */
public class HihigramUtilityToolsActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramUtilityToolsTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramUtilityToolsInfo));
        String lastScan = HihigramPrefs.getString(HihigramFeatureKeys.UTIL_LAST_SCAN_RESULT, "");
        if (!lastScan.isEmpty()) {
            page.info(LocaleController.formatString(R.string.HihigramUtilityToolsLastScan,
                    lastScan.length() > 200 ? lastScan.substring(0, 200) : lastScan));
        }
        long lastCleanup = HihigramPrefs.getLong(HihigramFeatureKeys.UTIL_LAST_CLEANUP_AT, 0);
        String lastCleanupText = lastCleanup <= 0
                ? LocaleController.getString(R.string.HihigramUtilityToolsNever)
                : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                        .format(new java.util.Date(lastCleanup));
        page.info(LocaleController.formatString(R.string.HihigramUtilityToolsLastCleanup, lastCleanupText));

        page.header(LocaleController.getString(R.string.HihigramUtilityToolsStorageHeader));
        page.toggle(HihigramFeatureKeys.UTIL_DUPLICATE_SCAN,
                LocaleController.getString(R.string.HihigramUtilityToolsDuplicateToggle),
                LocaleController.getString(R.string.HihigramUtilityToolsDuplicateToggleAbout), false);
        page.action(LocaleController.getString(R.string.HihigramUtilityToolsDuplicateScan), LocaleController.getString(R.string.HihigramUtilityToolsDuplicateScanAbout), a -> {
                    toast(R.string.HihigramUtilityToolsDuplicateScanStarted);
                    Utilities.globalQueue.postRunnable(() -> {
                        final String result = HihigramUtilityTools.scanDuplicates();
                        AndroidUtilities.runOnUIThread(() -> {
                            if (getParentActivity() == null) {
                                return;
                            }
                            rebuild();
                            showMessage(LocaleController.getString(
                                    R.string.HihigramUtilityToolsDuplicateScan), result);
                        });
                    });
                });
        page.numeric(HihigramFeatureKeys.UTIL_DOWNLOAD_RETENTION_DAYS,
                LocaleController.getString(R.string.HihigramUtilityToolsRetention),
                LocaleController.getString(R.string.HihigramUtilityToolsRetentionAbout), "30");
        page.action(LocaleController.getString(R.string.HihigramUtilityToolsCleanup), LocaleController.getString(R.string.HihigramUtilityToolsCleanupAbout), a -> {
                    toast(R.string.HihigramUtilityToolsCleanupStarted);
                    Utilities.globalQueue.postRunnable(() -> {
                        final String result = HihigramUtilityTools.cleanupOldDownloads();
                        AndroidUtilities.runOnUIThread(() -> {
                            if (getParentActivity() == null) {
                                return;
                            }
                            rebuild();
                            showMessage(LocaleController.getString(
                                    R.string.HihigramUtilityToolsCleanup), result);
                        });
                    });
                });

        page.header(LocaleController.getString(R.string.HihigramUtilityToolsChannelsHeader));
        page.multiline(HihigramFeatureKeys.UTIL_CHANNEL_LEAVE_LIST,
                LocaleController.getString(R.string.HihigramUtilityToolsChannelList),
                LocaleController.getString(R.string.HihigramUtilityToolsChannelListAbout), "");
        page.toggle(HihigramFeatureKeys.UTIL_BATCH_LEAVE_CONFIRM,
                LocaleController.getString(R.string.HihigramUtilityToolsLeaveConfirm),
                LocaleController.getString(R.string.HihigramUtilityToolsLeaveConfirmAbout), true);
        page.action(LocaleController.getString(R.string.HihigramUtilityToolsLeavePreview), LocaleController.getString(R.string.HihigramUtilityToolsLeavePreviewAbout), a -> {
                    String preview = HihigramUtilityTools.previewChannelCandidates(UserConfig.selectedAccount);
                    showMessage(LocaleController.getString(R.string.HihigramUtilityToolsLeavePreview), preview);
                });
        page.action(LocaleController.getString(R.string.HihigramUtilityToolsLeaveAction), LocaleController.getString(R.string.HihigramUtilityToolsLeaveActionAbout), a -> confirmLeaveChannels());

        page.header(LocaleController.getString(R.string.HihigramUtilityToolsSecurityHeader));
        page.toggle(HihigramFeatureKeys.UTIL_SECURITY_CHECK,
                LocaleController.getString(R.string.HihigramUtilityToolsSecurityCheckToggle),
                LocaleController.getString(R.string.HihigramUtilityToolsSecurityCheckToggleAbout), true);
        page.action(LocaleController.getString(R.string.HihigramUtilityToolsSecurityCheck), LocaleController.getString(R.string.HihigramUtilityToolsSecurityCheckAbout), a -> {
                    if (!HihigramPrefs.getBool(HihigramFeatureKeys.UTIL_SECURITY_CHECK, true)) {
                        toast(R.string.HihigramUtilityToolsSecurityCheckOff);
                        return;
                    }
                    showMessage(LocaleController.getString(R.string.HihigramUtilityToolsSecurityCheck),
                            HihigramUtilityTools.securityCheck());
                });
        page.toggle(HihigramFeatureKeys.UTIL_QUICKSHARE_SAFE_PATH,
                LocaleController.getString(R.string.HihigramUtilityToolsQuickShare),
                LocaleController.getString(R.string.HihigramUtilityToolsQuickShareAbout), false);
    }

    private void confirmLeaveChannels() {
        if (getParentActivity() == null) {
            return;
        }
        final List<long[]> candidates = HihigramUtilityTools.channelCandidates(UserConfig.selectedAccount);
        if (candidates.isEmpty()) {
            toast(R.string.HihigramUtilityToolsLeaveEmpty);
            return;
        }
        if (!HihigramPrefs.getBool(HihigramFeatureKeys.UTIL_BATCH_LEAVE_CONFIRM, true)) {
            doLeave(candidates);
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(getString(R.string.HihigramUtilityToolsLeaveAction))
                .setMessage(LocaleController.formatString(R.string.HihigramUtilityToolsLeaveConfirmMessage,
                        candidates.size()))
                .setPositiveButton(getString(R.string.OK), (d, which) -> doLeave(candidates))
                .setNegativeButton(getString(R.string.Cancel), null)
                .create();
        showDialog(dialog);
    }

    private void doLeave(List<long[]> candidates) {
        List<Long> ids = new ArrayList<>();
        for (long[] item : candidates) {
            ids.add(item[0]);
        }
        int count = HihigramUtilityTools.leaveChannels(UserConfig.selectedAccount, ids);
        toast(LocaleController.formatString(R.string.HihigramUtilityToolsLeaveDone, count));
    }
}
