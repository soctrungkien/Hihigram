package org.telegram.ui.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramReader2;

import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** New idea 5/8: Reader 2.0 and message reader settings. */
public class HihigramReader2Activity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramReader2Title);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramReader2Info));
        List<HihigramReader2.MediaBookmark> bookmarks = HihigramReader2.getMediaBookmarks();
        page.info(LocaleController.formatString(R.string.HihigramReader2BookmarkCount, bookmarks.size()));

        page.header(LocaleController.getString(R.string.HihigramReader2BookmarksHeader));
        page.action(LocaleController.getString(R.string.HihigramReader2AddBookmark),
                LocaleController.getString(R.string.HihigramReader2AddBookmarkAbout), R.drawable.msg_saved,
                a -> addBookmark());
        page.action(LocaleController.getString(R.string.HihigramReader2ShowBookmarks),
                LocaleController.getString(R.string.HihigramReader2ShowBookmarksAbout), R.drawable.msg_info,
                a -> showBookmarks());
        page.action(LocaleController.getString(R.string.HihigramReader2RemoveBookmark),
                LocaleController.getString(R.string.HihigramReader2RemoveBookmarkAbout), R.drawable.msg_delete,
                a -> removeBookmark());

        page.header(LocaleController.getString(R.string.HihigramReader2ReadingHeader));
        page.toggle(HihigramFeatureKeys.READER2_SPOILER_COLLAPSE,
                LocaleController.getString(R.string.HihigramReader2SpoilerCollapse),
                LocaleController.getString(R.string.HihigramReader2SpoilerCollapseAbout), false);
        page.choice(HihigramFeatureKeys.READER2_BUBBLE_STYLE,
                LocaleController.getString(R.string.HihigramReader2BubbleStyle),
                LocaleController.getString(R.string.HihigramReader2BubbleStyleAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramReader2BubbleDefault),
                        LocaleController.getString(R.string.HihigramReader2BubbleCompact),
                        LocaleController.getString(R.string.HihigramReader2BubbleBordered),
                        LocaleController.getString(R.string.HihigramReader2BubbleFlat)
                },
                new String[]{"default", "compact", "bordered", "flat"}, "default");
        page.toggle(HihigramFeatureKeys.READER2_QUICK_TRANSLATE,
                LocaleController.getString(R.string.HihigramReader2QuickTranslate),
                LocaleController.getString(R.string.HihigramReader2QuickTranslateAbout), false);
        page.toggle(HihigramFeatureKeys.READER2_CONTINUOUS,
                LocaleController.getString(R.string.HihigramReader2Continuous),
                LocaleController.getString(R.string.HihigramReader2ContinuousAbout), false);
        page.toggle(HihigramFeatureKeys.READER2_TTS_AUTO_NEXT,
                LocaleController.getString(R.string.HihigramReader2TtsAutoNext),
                LocaleController.getString(R.string.HihigramReader2TtsAutoNextAbout), false);

        page.header(LocaleController.getString(R.string.HihigramReader2FeedHeader));
        page.toggle(HihigramFeatureKeys.READER2_FEED_PRUNER,
                LocaleController.getString(R.string.HihigramReader2FeedPruner),
                LocaleController.getString(R.string.HihigramReader2FeedPrunerAbout), false);
        page.text(HihigramFeatureKeys.READER2_FEED_KEYWORDS,
                LocaleController.getString(R.string.HihigramReader2FeedKeywords),
                LocaleController.getString(R.string.HihigramReader2FeedKeywordsAbout), "");
    }

    private void addBookmark() {
        promptText(getString(R.string.HihigramReader2AddBookmarkDialogId), "", false, idText -> {
            long dialogId;
            try {
                dialogId = Long.parseLong(idText.trim());
            } catch (Exception e) {
                toast(R.string.HihigramReader2AddBookmarkInvalid);
                return;
            }
            promptText(getString(R.string.HihigramReader2AddBookmarkMessageId), "", false, midText -> {
                int messageId;
                try {
                    messageId = Integer.parseInt(midText.trim());
                } catch (Exception e) {
                    toast(R.string.HihigramReader2AddBookmarkInvalid);
                    return;
                }
                promptText(getString(R.string.HihigramReader2AddBookmarkLabel), "", false, label -> {
                    boolean ok = HihigramReader2.addMediaBookmark(dialogId, messageId, label, "media");
                    rebuild();
                    toast(ok ? R.string.HihigramReader2AddBookmarkSaved
                            : R.string.HihigramReader2AddBookmarkDuplicate);
                });
            });
        });
    }

    private void removeBookmark() {
        promptText(getString(R.string.HihigramReader2AddBookmarkDialogId), "", false, idText -> {
            long dialogId;
            try {
                dialogId = Long.parseLong(idText.trim());
            } catch (Exception e) {
                toast(R.string.HihigramReader2AddBookmarkInvalid);
                return;
            }
            promptText(getString(R.string.HihigramReader2AddBookmarkMessageId), "", false, midText -> {
                int messageId;
                try {
                    messageId = Integer.parseInt(midText.trim());
                } catch (Exception e) {
                    toast(R.string.HihigramReader2AddBookmarkInvalid);
                    return;
                }
                boolean removed = HihigramReader2.removeMediaBookmark(dialogId, messageId);
                rebuild();
                toast(removed ? R.string.HihigramReader2RemoveBookmarkDone
                        : R.string.HihigramReader2RemoveBookmarkMissing);
            });
        });
    }

    private void showBookmarks() {
        List<HihigramReader2.MediaBookmark> list = HihigramReader2.getMediaBookmarks();
        if (list.isEmpty()) {
            showMessage(LocaleController.getString(R.string.HihigramReader2ShowBookmarks),
                    LocaleController.getString(R.string.HihigramReader2BookmarksEmpty));
            return;
        }
        StringBuilder builder = new StringBuilder();
        for (HihigramReader2.MediaBookmark bookmark : list) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(bookmark.dialogId).append(" / #").append(bookmark.messageId);
            if (!TextUtils.isEmpty(bookmark.label)) {
                builder.append(" · ").append(bookmark.label);
            }
        }
        showMessage(LocaleController.getString(R.string.HihigramReader2ShowBookmarks), builder.toString());
    }
}
