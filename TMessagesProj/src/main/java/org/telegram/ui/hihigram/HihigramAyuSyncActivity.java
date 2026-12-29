package org.telegram.ui.hihigram;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.hihigram.HihigramAyuSync;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-6 AyuSync read-state sync, WAL mode and drawer kill button. */
public class HihigramAyuSyncActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2AyuSyncTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramP2AyuSyncInfo));
        page.info(LocaleController.formatString(R.string.HihigramP2AyuSyncStatus, HihigramAyuSync.status()));
        page.toggle(HihigramFeatureKeys.AYU_SYNC_ENABLED,
                LocaleController.getString(R.string.HihigramP2AyuSyncEnabled), false);
        page.text(HihigramFeatureKeys.AYU_SYNC_ENDPOINT,
                LocaleController.getString(R.string.HihigramP2AyuSyncEndpoint),
                LocaleController.getString(R.string.HihigramP2AyuSyncEndpointAbout), "");
        page.text(HihigramFeatureKeys.AYU_SYNC_TOKEN,
                LocaleController.getString(R.string.HihigramP2AyuSyncToken), "", "");
        page.toggle(HihigramFeatureKeys.AYU_SYNC_READ_STATE,
                LocaleController.getString(R.string.HihigramP2AyuSyncReadState),
                LocaleController.getString(R.string.HihigramP2AyuSyncReadStateAbout), false);
        page.action(LocaleController.getString(R.string.HihigramP2AyuSyncPush),
                LocaleController.getString(R.string.HihigramP2AyuSyncPushAbout), R.drawable.msg_send,
                a -> sync(true));
        page.action(LocaleController.getString(R.string.HihigramP2AyuSyncPull),
                LocaleController.getString(R.string.HihigramP2AyuSyncPullAbout), R.drawable.msg_saved,
                a -> sync(false));

        page.header(LocaleController.getString(R.string.HihigramP2AyuSyncWalHeader));
        page.toggle(HihigramFeatureKeys.AYU_SYNC_WAL,
                LocaleController.getString(R.string.HihigramP2AyuSyncWal),
                LocaleController.getString(R.string.HihigramP2AyuSyncWalAbout), true);
        page.choice(HihigramFeatureKeys.AYU_SYNC_WAL_MODE,
                LocaleController.getString(R.string.HihigramP2AyuSyncWalMode),
                LocaleController.getString(R.string.HihigramP2AyuSyncWalModeAbout),
                new String[]{"WAL", "TRUNCATE", "NORMAL"},
                new String[]{HihigramAyuSync.WAL_WAL, HihigramAyuSync.WAL_TRUNCATE, HihigramAyuSync.WAL_NORMAL},
                HihigramAyuSync.WAL_WAL);

        page.header(LocaleController.getString(R.string.HihigramP2AyuSyncKillHeader));
        page.toggle(HihigramFeatureKeys.AYU_SYNC_KILL_BUTTON,
                LocaleController.getString(R.string.HihigramP2AyuSyncKillButton),
                LocaleController.getString(R.string.HihigramP2AyuSyncKillButtonAbout), false);
        page.toggle(HihigramFeatureKeys.AYU_SYNC_KILL_CONFIRM,
                LocaleController.getString(R.string.HihigramP2AyuSyncKillConfirm), true);
    }

    private void sync(boolean push) {
        final int account = UserConfig.selectedAccount;
        toast(push ? R.string.HihigramP2AyuSyncPushStarted : R.string.HihigramP2AyuSyncPullStarted);
        Utilities.globalQueue.postRunnable(() -> {
            final String result = push ? HihigramAyuSync.pushReadState(account) : HihigramAyuSync.pullReadState(account);
            AndroidUtilities.runOnUIThread(() -> {
                if (getParentActivity() == null) {
                    return;
                }
                rebuild();
                toast(result == null
                        ? LocaleController.getString(push ? R.string.HihigramP2AyuSyncPushDone : R.string.HihigramP2AyuSyncPullDone)
                        : result);
            });
        });
    }
}
