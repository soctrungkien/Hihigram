package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-7 Media privacy and viewer settings. */
public class HihigramMediaPrivacyActivity extends HihigramSettingsPageActivity {

    public HihigramMediaPrivacyActivity() {
    }

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramMediaPrivacyTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramMediaPrivacyInfo));
        page.toggle(HihigramFeatureKeys.KEEP_DISAPPEARING_MEDIA,
                LocaleController.getString(R.string.HihigramMediaPrivacyKeepDisappearing),
                LocaleController.getString(R.string.HihigramMediaPrivacyKeepDisappearingAbout), false);
        page.toggle(HihigramFeatureKeys.SECRET_MEDIA_SAVE,
                LocaleController.getString(R.string.HihigramMediaPrivacySecretSave),
                LocaleController.getString(R.string.HihigramMediaPrivacySecretSaveAbout), false);
        page.toggle(HihigramFeatureKeys.ALWAYS_SAVE_MEDIA,
                LocaleController.getString(R.string.HihigramMediaPrivacyAlwaysSave),
                LocaleController.getString(R.string.HihigramMediaPrivacyAlwaysSaveAbout), false);
        page.toggle(HihigramFeatureKeys.SHOW_MEDIA_FILE_SIZE,
                LocaleController.getString(R.string.HihigramMediaPrivacyShowSize),
                LocaleController.getString(R.string.HihigramMediaPrivacyShowSizeAbout), false);
        page.info(LocaleController.getString(R.string.HihigramMediaPrivacyNote));
    }
}
