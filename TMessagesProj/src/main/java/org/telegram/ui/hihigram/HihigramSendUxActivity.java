package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P0-6 Sending and display UX settings. */
public class HihigramSendUxActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramSendUxTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramSendUxInfo));
        page.header(LocaleController.getString(R.string.HihigramSendUxConfirmHeader));
        page.toggle(HihigramFeatureKeys.CONFIRM_STICKER, LocaleController.getString(R.string.HihigramSendUxConfirmSticker), false);
        page.toggle(HihigramFeatureKeys.CONFIRM_GIF, LocaleController.getString(R.string.HihigramSendUxConfirmGif), false);
        page.toggle(HihigramFeatureKeys.CONFIRM_VIDEO, LocaleController.getString(R.string.HihigramSendUxConfirmVideo), false);
        page.toggle(HihigramFeatureKeys.CONFIRM_VOICE, LocaleController.getString(R.string.HihigramSendUxConfirmVoice), false);

        page.header(LocaleController.getString(R.string.HihigramSendUxTextHeader));
        page.toggle(HihigramFeatureKeys.AUTO_INSERT_GIF_CAPTION, LocaleController.getString(R.string.HihigramSendUxGifCaption), false);
        page.toggle(HihigramFeatureKeys.AUTO_REPLACE_REPEAT, LocaleController.getString(R.string.HihigramSendUxReplaceRepeat), false);
        page.numeric(HihigramFeatureKeys.AUTO_REPLACE_REPEAT_THRESHOLD,
                LocaleController.getString(R.string.HihigramSendUxReplaceThreshold), "2-20", "3");
        page.toggle(HihigramFeatureKeys.AUTO_SPLIT_ENABLED, LocaleController.getString(R.string.HihigramSendUxAutoSplit), false);
        page.numeric(HihigramFeatureKeys.AUTO_SPLIT_LENGTH,
                LocaleController.getString(R.string.HihigramSendUxSplitLength), "100-4096", "4096");
        page.toggle(HihigramFeatureKeys.ADD_COMMA_AFTER_MENTION, LocaleController.getString(R.string.HihigramSendUxMentionComma), false);
        page.toggle(HihigramFeatureKeys.KEEP_FORMATTING_ON_SEND, LocaleController.getString(R.string.HihigramSendUxKeepFormatting), false);
        page.toggle(HihigramFeatureKeys.AUTO_QUOTE_REPLIES, LocaleController.getString(R.string.HihigramSendUxAutoQuote), false);

        page.header(LocaleController.getString(R.string.HihigramSendUxDisplayHeader));
        page.toggle(HihigramFeatureKeys.SHOW_VOTE_COUNT, LocaleController.getString(R.string.HihigramSendUxVoteCount), false);
        page.toggle(HihigramFeatureKeys.SHOW_POLL_RESULTS, LocaleController.getString(R.string.HihigramSendUxPollResults), false);
        page.toggle(HihigramFeatureKeys.SHOW_RECENT_ONLINE, LocaleController.getString(R.string.HihigramSendUxRecentOnline), false);
        page.toggle(HihigramFeatureKeys.SHOW_SERVICES_TIME, LocaleController.getString(R.string.HihigramSendUxServicesTime), false);
        page.toggle(HihigramFeatureKeys.SHOW_MEDIA_FILE_SIZE, LocaleController.getString(R.string.HihigramSendUxFileSize), false);
    }
}
