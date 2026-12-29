package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramPlayer2;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** New idea 9: Player 2.0 settings. */
public class HihigramPlayer2Activity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramPlayer2Title);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramPlayer2Info));
        page.choice(HihigramFeatureKeys.PLAYER2_STYLE,
                LocaleController.getString(R.string.HihigramPlayer2Style),
                LocaleController.getString(R.string.HihigramPlayer2StyleAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramPlayer2StyleClassic),
                        LocaleController.getString(R.string.HihigramPlayer2StyleCompact),
                        LocaleController.getString(R.string.HihigramPlayer2StyleM3),
                        LocaleController.getString(R.string.HihigramPlayer2StyleGlass)
                },
                new String[]{HihigramPlayer2.STYLE_CLASSIC, HihigramPlayer2.STYLE_COMPACT,
                        HihigramPlayer2.STYLE_M3, HihigramPlayer2.STYLE_GLASS},
                HihigramPlayer2.STYLE_CLASSIC);
        page.choice(HihigramFeatureKeys.PLAYER2_DECODER,
                LocaleController.getString(R.string.HihigramPlayer2Decoder),
                LocaleController.getString(R.string.HihigramPlayer2DecoderAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramPlayer2DecoderDefault),
                        LocaleController.getString(R.string.HihigramPlayer2DecoderExtended),
                        LocaleController.getString(R.string.HihigramPlayer2DecoderPrefer)
                },
                new String[]{"default", "extended_on", "extended_prefer"}, "default");
        page.choice(HihigramFeatureKeys.PLAYER2_CANVAS_STYLE,
                LocaleController.getString(R.string.HihigramPlayer2Canvas),
                LocaleController.getString(R.string.HihigramPlayer2CanvasAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramPlayer2CanvasOff),
                        LocaleController.getString(R.string.HihigramPlayer2CanvasBars),
                        LocaleController.getString(R.string.HihigramPlayer2CanvasWaves),
                        LocaleController.getString(R.string.HihigramPlayer2CanvasParticles)
                },
                new String[]{"off", "bars", "waves", "particles"}, "off");
        page.toggle(HihigramFeatureKeys.PLAYER2_PARTICLES,
                LocaleController.getString(R.string.HihigramPlayer2Particles),
                LocaleController.getString(R.string.HihigramPlayer2ParticlesAbout), false);
        page.toggle(HihigramFeatureKeys.PLAYER2_RHYTHM,
                LocaleController.getString(R.string.HihigramPlayer2Rhythm),
                LocaleController.getString(R.string.HihigramPlayer2RhythmAbout), false);
        page.toggle(HihigramFeatureKeys.PLAYER2_VOICE_TO_MUSIC,
                LocaleController.getString(R.string.HihigramPlayer2VoiceToMusic),
                LocaleController.getString(R.string.HihigramPlayer2VoiceToMusicAbout), false);
        page.numeric(HihigramFeatureKeys.PLAYER2_LYRICS_SIZE,
                LocaleController.getString(R.string.HihigramPlayer2LyricsSize),
                LocaleController.getString(R.string.HihigramPlayer2LyricsSizeAbout), "18");
        page.numeric(HihigramFeatureKeys.PLAYER2_SEEK_STEP,
                LocaleController.getString(R.string.HihigramPlayer2SeekStep),
                LocaleController.getString(R.string.HihigramPlayer2SeekStepAbout), "10");
        page.action(LocaleController.getString(R.string.HihigramPlayer2Summary), LocaleController.formatString(R.string.HihigramPlayer2SummaryValue,
                        HihigramPlayer2.style(), HihigramPlayer2.decoder(),
                        HihigramPlayer2.lyricsSize(), HihigramPlayer2.seekStep()), a -> showMessage(LocaleController.getString(R.string.HihigramPlayer2Summary),
                        LocaleController.formatString(R.string.HihigramPlayer2SummaryDetails,
                                HihigramPlayer2.style(), HihigramPlayer2.decoder(),
                                HihigramPlayer2.canvasStyle(), String.valueOf(HihigramPlayer2.lyricsSize()),
                                String.valueOf(HihigramPlayer2.seekStep()),
                                HihigramPlayer2.particles() ? getString(R.string.HihigramOn) : getString(R.string.HihigramOff),
                                HihigramPlayer2.rhythm() ? getString(R.string.HihigramOn) : getString(R.string.HihigramOff))));
    }
}
