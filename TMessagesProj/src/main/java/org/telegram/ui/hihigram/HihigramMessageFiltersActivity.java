package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-1 Message Filters 2.0 settings. */
public class HihigramMessageFiltersActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramFiltersTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramFiltersInfo));
        page.toggle(HihigramFeatureKeys.MESSAGE_FILTERS_ENABLED,
                LocaleController.getString(R.string.HihigramFiltersEnabled), false);
        page.choice(HihigramFeatureKeys.MESSAGE_FILTER_HIDE_MODE,
                LocaleController.getString(R.string.HihigramFiltersMode), null,
                new String[]{
                        LocaleController.getString(R.string.HihigramFiltersModeCollapse),
                        LocaleController.getString(R.string.HihigramFiltersModeHide),
                        LocaleController.getString(R.string.HihigramFiltersModeDim)
                },
                new String[]{"collapse", "hide", "dim"}, "collapse");
        page.toggle(HihigramFeatureKeys.MESSAGE_FILTER_TRANSLIT,
                LocaleController.getString(R.string.HihigramFiltersTranslit), true);
        page.toggle(HihigramFeatureKeys.MESSAGE_FILTER_ZALGO,
                LocaleController.getString(R.string.HihigramFiltersZalgo), false);
        page.multiline(HihigramFeatureKeys.MESSAGE_FILTER_RULES,
                LocaleController.getString(R.string.HihigramFiltersRules),
                LocaleController.getString(R.string.HihigramFiltersRulesHint), "");
        page.info(LocaleController.getString(R.string.HihigramFiltersRulesFormat));

        page.header(LocaleController.getString(R.string.HihigramFiltersReadingHeader));
        page.toggle(HihigramFeatureKeys.REVEAL_SPOILERS,
                LocaleController.getString(R.string.HihigramFiltersRevealSpoilers), false);
        page.toggle(HihigramFeatureKeys.SHOW_MESSAGE_TIME_SECONDS,
                LocaleController.getString(R.string.HihigramFiltersSeconds), false);
        page.toggle(HihigramFeatureKeys.LOCAL_EDIT_HISTORY,
                LocaleController.getString(R.string.HihigramFiltersEditHistory), false);

        page.header(LocaleController.getString(R.string.HihigramReader2Header));
        page.action(LocaleController.getString(R.string.HihigramReader2Open),
                LocaleController.getString(R.string.HihigramReader2OpenAbout), R.drawable.msg_channel,
                a -> a.presentFragment(new HihigramReader2Activity()));
    }
}
