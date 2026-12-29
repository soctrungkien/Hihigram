package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramProfileHeader;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-12 profile/header extras: custom title, contacts first, id date, last seen. */
public class HihigramProfileHeaderActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramProfileHeaderTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramProfileHeaderInfo));
        page.text(HihigramFeatureKeys.PROFILE_CUSTOM_APP_TITLE,
                LocaleController.getString(R.string.HihigramProfileHeaderAppTitle),
                LocaleController.getString(R.string.HihigramProfileHeaderAppTitleAbout), "");
        page.text(HihigramFeatureKeys.PROFILE_APP_IDENTITY_NAME,
                LocaleController.getString(R.string.HihigramProfileHeaderIdentity),
                LocaleController.getString(R.string.HihigramProfileHeaderIdentityAbout), "");
        page.header(LocaleController.getString(R.string.HihigramProfileHeaderProfileHeader));
        page.toggle(HihigramFeatureKeys.PROFILE_GROUP_CONTACTS_FIRST,
                LocaleController.getString(R.string.HihigramProfileHeaderContactsFirst),
                LocaleController.getString(R.string.HihigramProfileHeaderContactsFirstAbout), false);
        page.toggle(HihigramFeatureKeys.PROFILE_ID_DATE_ESTIMATOR,
                LocaleController.getString(R.string.HihigramProfileHeaderIdDate),
                LocaleController.getString(R.string.HihigramProfileHeaderIdDateAbout), false);
        page.toggle(HihigramFeatureKeys.PROFILE_OBSERVED_LAST_SEEN,
                LocaleController.getString(R.string.HihigramProfileHeaderObserved),
                LocaleController.getString(R.string.HihigramProfileHeaderObservedAbout), false);
        page.choice(HihigramFeatureKeys.PROFILE_LAST_SEEN_SOURCE,
                LocaleController.getString(R.string.HihigramProfileHeaderSource),
                LocaleController.getString(R.string.HihigramProfileHeaderSourceAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramProfileHeaderSourceId),
                        LocaleController.getString(R.string.HihigramProfileHeaderSourceObserved),
                        LocaleController.getString(R.string.HihigramProfileHeaderSourceBoth)
                },
                new String[]{"id_estimate", "observed", "both"}, "id_estimate");
        page.action(LocaleController.getString(R.string.HihigramProfileHeaderShowObserved),
                LocaleController.getString(R.string.HihigramProfileHeaderShowObservedAbout), R.drawable.msg_info,
                a -> showMessage(LocaleController.getString(R.string.HihigramProfileHeaderShowObserved),
                        HihigramProfileHeader.exportObserved()));
        page.action(LocaleController.getString(R.string.HihigramProfileHeaderClearObserved),
                LocaleController.getString(R.string.HihigramProfileHeaderClearObservedAbout), R.drawable.msg_delete,
                a -> {
                    HihigramProfileHeader.clearObserved();
                    toast(R.string.HihigramProfileHeaderObservedCleared);
                });
        page.action(LocaleController.getString(R.string.HihigramProfileHeaderPreview),
                LocaleController.getString(R.string.HihigramProfileHeaderPreviewAbout), R.drawable.msg_edit,
                a -> {
                    String title = HihigramProfileHeader.customAppTitle();
                    String identity = HihigramProfileHeader.appIdentityName();
                    String text = LocaleController.formatString(R.string.HihigramProfileHeaderPreviewValue,
                            HihigramProfileHeader.sanitizeTitle(title),
                            identity.isEmpty() ? "-" : identity);
                    showMessage(LocaleController.getString(R.string.HihigramProfileHeaderPreview), text);
                });
    }
}
