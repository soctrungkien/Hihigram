package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-10 PiP, playback and small chat UX settings. */
public class HihigramPipPlaybackActivity extends HihigramSettingsPageActivity {

    public HihigramPipPlaybackActivity() {
    }

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramPipTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramPipInfo));

        page.header(LocaleController.getString(R.string.HihigramPipBehaviorHeader));
        page.toggle(HihigramFeatureKeys.SWIPE_TO_PIP,
                LocaleController.getString(R.string.HihigramPipSwipe),
                LocaleController.getString(R.string.HihigramPipSwipeAbout), false);
        page.toggle(HihigramFeatureKeys.PAUSE_ON_MINIMIZE_VOICE,
                LocaleController.getString(R.string.HihigramPipPauseVoice),
                LocaleController.getString(R.string.HihigramPipPauseVoiceAbout), false);
        page.toggle(HihigramFeatureKeys.PAUSE_ON_MINIMIZE_ROUND,
                LocaleController.getString(R.string.HihigramPipPauseRound),
                LocaleController.getString(R.string.HihigramPipPauseRoundAbout), false);
        page.toggle(HihigramFeatureKeys.KEEP_ATTACH_BUTTON,
                LocaleController.getString(R.string.HihigramPipKeepAttach),
                LocaleController.getString(R.string.HihigramPipKeepAttachAbout), false);

        page.header(LocaleController.getString(R.string.HihigramPipChannelHeader));
        page.toggle(HihigramFeatureKeys.HIDE_CHANNEL_SEARCH_BUTTON,
                LocaleController.getString(R.string.HihigramPipHideSearch),
                LocaleController.getString(R.string.HihigramPipHideSearchAbout), false);
        page.toggle(HihigramFeatureKeys.HIDE_CHANNEL_CALL_BUTTON,
                LocaleController.getString(R.string.HihigramPipHideCall),
                LocaleController.getString(R.string.HihigramPipHideCallAbout), false);
        page.toggle(HihigramFeatureKeys.HIDE_CHANNEL_MONEY_BUTTON,
                LocaleController.getString(R.string.HihigramPipHideMoney),
                LocaleController.getString(R.string.HihigramPipHideMoneyAbout), false);

        page.header(LocaleController.getString(R.string.HihigramPipPlayerHeader));
        page.numeric(HihigramFeatureKeys.DOUBLE_TAP_SEEK_SECONDS,
                LocaleController.getString(R.string.HihigramPipDoubleTapSeek),
                LocaleController.getString(R.string.HihigramPipDoubleTapSeekAbout), "10");
        page.toggle(HihigramFeatureKeys.VOICE_AUTOPLAY_NEXT,
                LocaleController.getString(R.string.HihigramPipVoiceAutoplay),
                LocaleController.getString(R.string.HihigramPipVoiceAutoplayAbout), false);
        page.toggle(HihigramFeatureKeys.HDR_PHOTOS,
                LocaleController.getString(R.string.HihigramPipHdr),
                LocaleController.getString(R.string.HihigramPipHdrAbout), false);

        page.info(LocaleController.getString(R.string.HihigramPipNotice));
    }
}
