package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.TextUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramSpeech;
import org.telegram.ui.ActionBar.AlertDialog;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/**
 * P1-5 Speech settings: message TTS, engine mode/rate, system/offline speech
 * recognition and AI transcript post-processing.
 */
public class HihigramSpeechActivity extends HihigramSettingsPageActivity {

    private HihigramSpeech.TtsController ttsController;

    @Override
    protected CharSequence getPageTitle() {
        return getString(R.string.HihigramSpeechTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(getString(R.string.HihigramSpeechInfo));

        page.header(getString(R.string.HihigramSpeechTtsHeader));
        page.toggle(HihigramFeatureKeys.MESSAGE_TTS_ENABLED,
                getString(R.string.HihigramSpeechMessageTtsTitle),
                getString(R.string.HihigramSpeechMessageTtsAbout),
                false);
        page.choice(HihigramFeatureKeys.TTS_ENGINE_MODE,
                getString(R.string.HihigramSpeechTtsEngineTitle),
                getString(R.string.HihigramSpeechTtsEngineAbout),
                new String[]{
                        getString(R.string.HihigramSpeechTtsEngineSystem),
                        getString(R.string.HihigramSpeechTtsEngineDefault)
                },
                new String[]{
                        HihigramSpeech.TTS_MODE_SYSTEM,
                        HihigramSpeech.TTS_MODE_DEFAULT
                },
                HihigramSpeech.TTS_MODE_SYSTEM);
        page.text(HihigramFeatureKeys.TTS_RATE,
                getString(R.string.HihigramSpeechTtsRateTitle),
                getString(R.string.HihigramSpeechTtsRateAbout),
                "1.0");
        page.action(getString(R.string.HihigramSpeechTestVoiceTitle),
                getString(R.string.HihigramSpeechTestVoiceAbout),
                R.drawable.msg_voice_pip,
                a -> testVoice());

        page.header(getString(R.string.HihigramSpeechSttHeader));
        page.toggle(HihigramFeatureKeys.OFFLINE_STT_ENABLED,
                getString(R.string.HihigramSpeechOfflineSttTitle),
                getString(R.string.HihigramSpeechOfflineSttAbout),
                false);
        page.toggle(HihigramFeatureKeys.SYSTEM_STT_ENABLED,
                getString(R.string.HihigramSpeechSystemSttTitle),
                getString(R.string.HihigramSpeechSystemSttAbout),
                true);
        page.text(HihigramFeatureKeys.STT_LANGUAGE,
                getString(R.string.HihigramSpeechSttLanguageTitle),
                getString(R.string.HihigramSpeechSttLanguageAbout),
                "");
        page.action(getString(R.string.HihigramSpeechTestSttTitle),
                getString(R.string.HihigramSpeechTestSttAbout),
                R.drawable.msg_settings,
                a -> showRecognitionStatus());

        page.header(getString(R.string.HihigramSpeechAiHeader));
        page.toggle(HihigramFeatureKeys.AI_STT_POSTPROCESS,
                getString(R.string.HihigramSpeechAiEnabledTitle),
                getString(R.string.HihigramSpeechAiEnabledAbout),
                false);
        page.multiline(HihigramFeatureKeys.AI_STT_POSTPROCESS_PROMPT,
                getString(R.string.HihigramSpeechAiPromptTitle),
                getString(R.string.HihigramSpeechAiPromptAbout),
                "");

        page.header(getString(R.string.HihigramSubtitlesTitle));
        page.info(getString(R.string.HihigramSubtitlesInfo));
        page.toggle(HihigramFeatureKeys.SUB2_ENABLED,
                getString(R.string.HihigramSubtitlesEnabled),
                getString(R.string.HihigramSubtitlesEnabledAbout), false);
        page.choice(HihigramFeatureKeys.SUB2_MODE,
                getString(R.string.HihigramSubtitlesMode),
                getString(R.string.HihigramSubtitlesModeAbout),
                new String[]{
                        getString(R.string.HihigramSubtitlesModeOffline),
                        getString(R.string.HihigramSubtitlesModeSystem),
                        getString(R.string.HihigramSubtitlesModeOnline)
                },
                new String[]{org.telegram.messenger.hihigram.HihigramSubtitles.MODE_OFFLINE,
                        org.telegram.messenger.hihigram.HihigramSubtitles.MODE_SYSTEM,
                        org.telegram.messenger.hihigram.HihigramSubtitles.MODE_ONLINE},
                org.telegram.messenger.hihigram.HihigramSubtitles.MODE_OFFLINE);
        page.action(getString(R.string.HihigramSubtitlesTitle),
                getString(R.string.HihigramSubtitlesOpenAbout), R.drawable.msg_voice_pip,
                a -> a.presentFragment(new HihigramSubtitlesActivity()));
    }

    @Override
    protected void onPreferenceChanged(String key) {
        if (HihigramFeatureKeys.TTS_RATE.equals(key)) {
            float rate = HihigramSpeech.parseTtsRate(
                    HihigramPrefs.getString(HihigramFeatureKeys.TTS_RATE, "1.0"));
            HihigramPrefs.setString(HihigramFeatureKeys.TTS_RATE, HihigramSpeech.formatTtsRate(rate));
            refresh();
        } else if (HihigramFeatureKeys.TTS_ENGINE_MODE.equals(key)) {
            resetTts();
        } else if (HihigramFeatureKeys.MESSAGE_TTS_ENABLED.equals(key)
                && !HihigramSpeech.isMessageTtsEnabled()) {
            if (ttsController != null) {
                ttsController.stop();
            }
        }
    }

    private void resetTts() {
        if (ttsController != null) {
            ttsController.shutdown();
            ttsController = null;
        }
    }

    private void testVoice() {
        if (getParentActivity() == null) {
            return;
        }
        if (ttsController == null) {
            ttsController = new HihigramSpeech.TtsController();
        }
        final HihigramSpeech.TtsController controller = ttsController;
        final String sample = getString(R.string.HihigramSpeechTestVoiceSample);
        final float rate = HihigramSpeech.getTtsRate();
        final String language = HihigramSpeech.getSttLanguage();
        controller.init(language, (success, error) -> {
            if (getParentActivity() == null) {
                return;
            }
            if (!success) {
                showTtsError(error);
                return;
            }
            if (!controller.speak(sample, rate)) {
                showTtsError(error);
            }
        });
    }

    private void showTtsError(String error) {
        Context context = getParentActivity();
        if (context == null) {
            return;
        }
        String message = getString(R.string.HihigramSpeechTtsUnavailable);
        if (!TextUtils.isEmpty(error)) {
            message = message + "\n\n" + error;
        }
        showDialog(new AlertDialog.Builder(context, getResourceProvider())
                .setTitle(getString(R.string.HihigramSpeechTestVoiceFailed))
                .setMessage(message)
                .setPositiveButton(getString(R.string.OK), null)
                .create());
    }

    private void showRecognitionStatus() {
        Context context = getParentActivity();
        if (context == null) {
            return;
        }
        String yes = getString(R.string.HihigramSpeechYes);
        String no = getString(R.string.HihigramSpeechNo);
        boolean available = HihigramSpeech.isSpeechRecognizerAvailable(context);
        boolean service = HihigramSpeech.hasSpeechRecognitionService(context);
        String language = HihigramSpeech.getSttLanguage();
        StringBuilder message = new StringBuilder();
        message.append(LocaleController.formatString(R.string.HihigramSpeechSttStatusAvailable,
                available ? yes : no));
        message.append('\n').append(LocaleController.formatString(R.string.HihigramSpeechSttStatusService,
                service ? yes : no));
        message.append('\n').append(LocaleController.formatString(R.string.HihigramSpeechSttStatusEnabled,
                HihigramSpeech.isSystemSttEnabled() ? yes : no));
        message.append('\n').append(LocaleController.formatString(R.string.HihigramSpeechSttStatusOffline,
                HihigramSpeech.isOfflineSttEnabled() ? yes : no));
        message.append('\n').append(LocaleController.formatString(R.string.HihigramSpeechSttStatusOfflineSupported,
                HihigramSpeech.isOfflineSttSupported(context) ? yes : no));
        message.append('\n').append(LocaleController.formatString(R.string.HihigramSpeechSttStatusLanguage,
                TextUtils.isEmpty(language)
                        ? getString(R.string.HihigramSpeechSttStatusDefaultLanguage) : language));
        showDialog(new AlertDialog.Builder(context, getResourceProvider())
                .setTitle(getString(R.string.HihigramSpeechSttStatusTitle))
                .setMessage(message.toString())
                .setPositiveButton(getString(R.string.OK), null)
                .create());
    }

    @Override
    public void onPause() {
        if (ttsController != null) {
            ttsController.stop();
        }
        super.onPause();
    }

    @Override
    public void onFragmentDestroy() {
        resetTts();
        super.onFragmentDestroy();
    }
}
