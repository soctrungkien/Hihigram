package org.telegram.ui.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramSubtitles;

import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** New idea 13: offline speech & subtitles settings plus SRT test parser. */
public class HihigramSubtitlesActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramSubtitlesTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramSubtitlesInfo));
        page.toggle(HihigramFeatureKeys.SUB2_ENABLED,
                LocaleController.getString(R.string.HihigramSubtitlesEnabled),
                LocaleController.getString(R.string.HihigramSubtitlesEnabledAbout), false);
        page.choice(HihigramFeatureKeys.SUB2_MODE,
                LocaleController.getString(R.string.HihigramSubtitlesMode),
                LocaleController.getString(R.string.HihigramSubtitlesModeAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramSubtitlesModeOffline),
                        LocaleController.getString(R.string.HihigramSubtitlesModeSystem),
                        LocaleController.getString(R.string.HihigramSubtitlesModeOnline)
                },
                new String[]{HihigramSubtitles.MODE_OFFLINE, HihigramSubtitles.MODE_SYSTEM,
                        HihigramSubtitles.MODE_ONLINE},
                HihigramSubtitles.MODE_OFFLINE);
        page.text(HihigramFeatureKeys.SUB2_LANGUAGE,
                LocaleController.getString(R.string.HihigramSubtitlesLanguage),
                LocaleController.getString(R.string.HihigramSubtitlesLanguageAbout), "auto");
        page.toggle(HihigramFeatureKeys.SUB2_AUTO_TRANSCRIBE,
                LocaleController.getString(R.string.HihigramSubtitlesAutoTranscribe),
                LocaleController.getString(R.string.HihigramSubtitlesAutoTranscribeAbout), false);
        page.choice(HihigramFeatureKeys.SUB2_PROVIDER,
                LocaleController.getString(R.string.HihigramSubtitlesProvider),
                LocaleController.getString(R.string.HihigramSubtitlesProviderAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramSubtitlesProviderSystem),
                        LocaleController.getString(R.string.HihigramSubtitlesProviderAi),
                        LocaleController.getString(R.string.HihigramSubtitlesProviderVosk)
                },
                new String[]{HihigramSubtitles.PROVIDER_SYSTEM, HihigramSubtitles.PROVIDER_AI,
                        HihigramSubtitles.PROVIDER_VOSK},
                HihigramSubtitles.PROVIDER_SYSTEM);
        page.toggle(HihigramFeatureKeys.SUB2_AUTO_TRANSLATE,
                LocaleController.getString(R.string.HihigramSubtitlesAutoTranslate),
                LocaleController.getString(R.string.HihigramSubtitlesAutoTranslateAbout), false);
        page.numeric(HihigramFeatureKeys.SUB2_FONT_SIZE,
                LocaleController.getString(R.string.HihigramSubtitlesFontSize),
                LocaleController.getString(R.string.HihigramSubtitlesFontSizeAbout), "16");
        page.action(LocaleController.getString(R.string.HihigramSubtitlesTest),
                LocaleController.getString(R.string.HihigramSubtitlesTestAbout), R.drawable.msg_edit,
                a -> promptText(getString(R.string.HihigramSubtitlesTestHint),
                        "1\n00:00:01,000 --> 00:00:02,500\nXin chao\n", true, value -> {
                            List<HihigramSubtitles.Cue> cues = HihigramSubtitles.parseSrt(value);
                            if (cues.isEmpty()) {
                                showMessage(LocaleController.getString(R.string.HihigramSubtitlesTest),
                                        LocaleController.getString(R.string.HihigramSubtitlesTestEmpty));
                                return;
                            }
                            String text = LocaleController.formatString(R.string.HihigramSubtitlesTestResult,
                                    cues.size(), HihigramSubtitles.formatTime(cues.get(0).startMs),
                                    cues.get(0).text);
                            showMessage(LocaleController.getString(R.string.HihigramSubtitlesTest), text);
                        }));
        String current = TextUtils.isEmpty(HihigramSubtitles.language()) ? "auto" : HihigramSubtitles.language();
        page.info(LocaleController.formatString(R.string.HihigramSubtitlesStatus,
                current, HihigramSubtitles.fontSize()));
    }
}
