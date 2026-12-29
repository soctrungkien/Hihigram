package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-4 Pinned emojis/hashtags and recent stickers. */
public class HihigramPinnedContentActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramPinnedTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramPinnedInfo));
        page.header(LocaleController.getString(R.string.HihigramPinnedEmojiHeader));
        page.toggle(HihigramFeatureKeys.PINNED_EMOJIS_ENABLED,
                LocaleController.getString(R.string.HihigramPinnedEmojisEnabled), false);
        page.multiline(HihigramFeatureKeys.PINNED_EMOJIS_LIST,
                LocaleController.getString(R.string.HihigramPinnedEmojisList),
                LocaleController.getString(R.string.HihigramPinnedEmojiHint), "");
        page.toggle(HihigramFeatureKeys.HIDE_RECENT_EMOJIS,
                LocaleController.getString(R.string.HihigramPinnedHideRecentEmojis), false);

        page.header(LocaleController.getString(R.string.HihigramPinnedHashtagHeader));
        page.toggle(HihigramFeatureKeys.PINNED_HASHTAGS_ENABLED,
                LocaleController.getString(R.string.HihigramPinnedHashtagsEnabled), false);
        page.multiline(HihigramFeatureKeys.PINNED_HASHTAGS_LIST,
                LocaleController.getString(R.string.HihigramPinnedHashtagsList),
                LocaleController.getString(R.string.HihigramPinnedHashtagHint), "");

        page.header(LocaleController.getString(R.string.HihigramPinnedStickerHeader));
        page.toggle(HihigramFeatureKeys.UNLIMITED_RECENT_STICKERS,
                LocaleController.getString(R.string.HihigramPinnedUnlimitedStickers), false);
        page.toggle(HihigramFeatureKeys.REMOVE_FAV_FROM_RECENT_STICKERS,
                LocaleController.getString(R.string.HihigramPinnedRemoveFav), false);
    }
}
