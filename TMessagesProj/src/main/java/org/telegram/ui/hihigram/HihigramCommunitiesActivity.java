package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-12 hide communities, stories archiving, mentions and non-contacts. */
public class HihigramCommunitiesActivity extends HihigramSettingsPageActivity {

    public HihigramCommunitiesActivity() {
    }

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramCommunitiesTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramCommunitiesInfo));
        page.choice(HihigramFeatureKeys.HIDE_COMMUNITIES_MODE,
                LocaleController.getString(R.string.HihigramCommunitiesHideMode),
                LocaleController.getString(R.string.HihigramCommunitiesHideModeAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramCommunitiesModeOff),
                        LocaleController.getString(R.string.HihigramCommunitiesModeAvatar),
                        LocaleController.getString(R.string.HihigramCommunitiesModeAll)
                },
                new String[]{"off", "avatar", "all"}, "off");
        page.header(LocaleController.getString(R.string.HihigramCommunitiesStoriesHeader));
        page.toggle(HihigramFeatureKeys.HIDE_ARCHIVED_STORIES,
                LocaleController.getString(R.string.HihigramCommunitiesHideArchivedStories), false);
        page.toggle(HihigramFeatureKeys.ARCHIVE_STORIES_AUTO,
                LocaleController.getString(R.string.HihigramCommunitiesArchiveAuto), false);
        page.header(LocaleController.getString(R.string.HihigramCommunitiesNotifyHeader));
        page.toggle(HihigramFeatureKeys.IGNORE_MENTIONS,
                LocaleController.getString(R.string.HihigramCommunitiesIgnoreMentions), false);
        page.toggle(HihigramFeatureKeys.SILENCE_NON_CONTACTS,
                LocaleController.getString(R.string.HihigramCommunitiesSilenceNonContacts), false);
    }
}
