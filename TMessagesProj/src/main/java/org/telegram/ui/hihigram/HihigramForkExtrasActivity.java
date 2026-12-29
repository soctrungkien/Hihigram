package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** Extra composer, chat-list and profile utilities ported from popular forks. */
public class HihigramForkExtrasActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramForkExtrasTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramForkExtrasInfo));
        page.toggle(HihigramFeatureKeys.PLAIN_TEXT_PASTE,
                LocaleController.getString(R.string.HihigramPlainTextPasteTitle),
                LocaleController.getString(R.string.HihigramPlainTextPasteAbout), false);
        page.toggle(HihigramFeatureKeys.MENTION_BY_ID,
                LocaleController.getString(R.string.HihigramMentionByIdTitle),
                LocaleController.getString(R.string.HihigramMentionByIdAbout), false);
        page.toggle(HihigramFeatureKeys.HIDE_NEW_CHAT_FAB,
                LocaleController.getString(R.string.HihigramHideNewChatFabTitle),
                LocaleController.getString(R.string.HihigramHideNewChatFabAbout), false);
        page.toggle(HihigramFeatureKeys.COPY_PROFILE_NAME,
                LocaleController.getString(R.string.HihigramCopyProfileNameTitle),
                LocaleController.getString(R.string.HihigramCopyProfileNameAbout), false);
        page.toggle(HihigramFeatureKeys.DEFAULT_HIDE_FORWARD_SENDER,
                LocaleController.getString(R.string.HihigramDefaultHideForwardSenderTitle),
                LocaleController.getString(R.string.HihigramDefaultHideForwardSenderAbout), false);
    }

    @Override
    protected void onPreferenceChanged(String key) {
        getNotificationCenter().postNotificationName(NotificationCenter.reloadInterface);
    }
}
