package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramFeed2;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-9 Feed 2.0 categories, source mode and unread badge. */
public class HihigramFeed2Activity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2Feed2Title);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramP2Feed2Info));
        page.choice(HihigramFeatureKeys.FEED_SOURCE_MODE,
                LocaleController.getString(R.string.HihigramP2Feed2Source),
                LocaleController.getString(R.string.HihigramP2Feed2SourceAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2Feed2SourceAll),
                        LocaleController.getString(R.string.HihigramP2Feed2SourceSelected),
                        LocaleController.getString(R.string.HihigramP2Feed2SourceUnarchived)
                },
                new String[]{HihigramFeed2.SOURCE_ALL, HihigramFeed2.SOURCE_SELECTED, HihigramFeed2.SOURCE_UNARCHIVED},
                HihigramFeed2.SOURCE_ALL);
        page.multiline(HihigramFeatureKeys.FEED_CATEGORIES,
                LocaleController.getString(R.string.HihigramP2Feed2Categories),
                LocaleController.getString(R.string.HihigramP2Feed2CategoriesAbout), "");
        page.toggle(HihigramFeatureKeys.FEED_UNREAD_BADGE,
                LocaleController.getString(R.string.HihigramP2Feed2UnreadBadge),
                LocaleController.getString(R.string.HihigramP2Feed2UnreadBadgeAbout), false);
        page.toggle(HihigramFeatureKeys.FEED_HIDE_MUTED,
                LocaleController.getString(R.string.HihigramP2Feed2HideMuted),
                LocaleController.getString(R.string.HihigramP2Feed2HideMutedAbout), false);
        page.numeric(HihigramFeatureKeys.FEED_MIN_FORWARD,
                LocaleController.getString(R.string.HihigramP2Feed2MinForward),
                LocaleController.getString(R.string.HihigramP2Feed2MinForwardAbout), "0");
        page.text(HihigramFeatureKeys.FEED_KEYWORD_FILTER,
                LocaleController.getString(R.string.HihigramP2Feed2Keywords),
                LocaleController.getString(R.string.HihigramP2Feed2KeywordsAbout), "");
        page.toggle(HihigramFeatureKeys.FEED_AUTO_MARK_READ,
                LocaleController.getString(R.string.HihigramP2Feed2AutoMarkRead),
                LocaleController.getString(R.string.HihigramP2Feed2AutoMarkReadAbout), false);
        page.action(LocaleController.getString(R.string.HihigramP2Feed2Summary),
                HihigramFeed2.describe(), R.drawable.msg_info,
                a -> showMessage(LocaleController.getString(R.string.HihigramP2Feed2Summary), HihigramFeed2.describe()));
        page.action(LocaleController.getString(R.string.HihigramP2Feed2Open),
                LocaleController.getString(R.string.HihigramP2Feed2OpenAbout), R.drawable.msg_channel,
                a -> a.presentFragment(new com.exteragram.messenger.feed.ui.FeedActivity()));
    }
}
