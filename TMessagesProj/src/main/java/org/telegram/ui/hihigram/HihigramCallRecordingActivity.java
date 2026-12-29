package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramCallRecorder;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-7 Call Recording with an explicit local-law notice. */
public class HihigramCallRecordingActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2CallRecordTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramP2CallRecordInfo));
        page.info(LocaleController.getString(R.string.HihigramP2CallRecordLegal));
        page.toggle(HihigramFeatureKeys.CALL_RECORD_ENABLED,
                LocaleController.getString(R.string.HihigramP2CallRecordEnabled),
                LocaleController.getString(R.string.HihigramP2CallRecordEnabledAbout), false);
        page.toggle(HihigramFeatureKeys.CALL_RECORD_NOTICE,
                LocaleController.getString(R.string.HihigramP2CallRecordNotice),
                LocaleController.getString(R.string.HihigramP2CallRecordNoticeAbout), true);
        page.choice(HihigramFeatureKeys.CALL_RECORD_MODE,
                LocaleController.getString(R.string.HihigramP2CallRecordMode),
                LocaleController.getString(R.string.HihigramP2CallRecordModeAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2CallRecordModeVoice),
                        LocaleController.getString(R.string.HihigramP2CallRecordModeMic)
                },
                new String[]{"voice_communication", "mic"}, "voice_communication");
        page.choice(HihigramFeatureKeys.CALL_RECORD_FORMAT,
                LocaleController.getString(R.string.HihigramP2CallRecordFormat),
                null, new String[]{"M4A (AAC)", "3GP (AAC)"}, new String[]{"m4a", "3gp"}, "m4a");
        page.numeric(HihigramFeatureKeys.CALL_RECORD_KEEP_DAYS,
                LocaleController.getString(R.string.HihigramP2CallRecordKeepDays),
                LocaleController.getString(R.string.HihigramP2CallRecordKeepDaysAbout), "30");
        page.action(LocaleController.getString(R.string.HihigramP2CallRecordLast),
                HihigramCallRecorder.summary(), R.drawable.msg_voice_pip,
                a -> showMessage(LocaleController.getString(R.string.HihigramP2CallRecordLast),
                        HihigramCallRecorder.summary()));
        page.action(LocaleController.getString(R.string.HihigramP2CallRecordCleanup),
                LocaleController.getString(R.string.HihigramP2CallRecordCleanupAbout), R.drawable.msg_delete,
                a -> {
                    int removed = HihigramCallRecorder.cleanupOldRecordings();
                    toast(LocaleController.formatString(R.string.HihigramP2CallRecordCleanupDone, removed));
                    rebuild();
                });
    }
}
