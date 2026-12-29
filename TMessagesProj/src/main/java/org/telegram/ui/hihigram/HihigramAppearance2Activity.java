package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-1 Theme/UI/Player 2.0, Material 3 styles and liquid glass. */
public class HihigramAppearance2Activity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2AppearanceTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramP2AppearanceInfo));
        page.header(LocaleController.getString(R.string.HihigramP2AppearanceM3Header));
        page.choice(HihigramFeatureKeys.APPEARANCE_M3_LIST_STYLE,
                LocaleController.getString(R.string.HihigramP2AppearanceM3List),
                LocaleController.getString(R.string.HihigramP2AppearanceM3ListAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2StyleDefault),
                        LocaleController.getString(R.string.HihigramP2StyleM3),
                        LocaleController.getString(R.string.HihigramP2StyleExpressive)
                },
                new String[]{"default", "m3", "expressive"}, "default");
        page.choice(HihigramFeatureKeys.APPEARANCE_M3_PLAYER_STYLE,
                LocaleController.getString(R.string.HihigramP2AppearanceM3Player),
                LocaleController.getString(R.string.HihigramP2AppearanceM3PlayerAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2StyleDefault),
                        LocaleController.getString(R.string.HihigramP2StyleM3),
                        LocaleController.getString(R.string.HihigramP2StyleGlass)
                },
                new String[]{"default", "m3", "glass"}, "default");
        page.choice(HihigramFeatureKeys.APPEARANCE_M3_QR_STYLE,
                LocaleController.getString(R.string.HihigramP2AppearanceM3Qr),
                LocaleController.getString(R.string.HihigramP2AppearanceM3QrAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2StyleDefault),
                        LocaleController.getString(R.string.HihigramP2StyleM3)
                },
                new String[]{"default", "m3"}, "default");

        page.header(LocaleController.getString(R.string.HihigramP2AppearanceGlassHeader));
        page.toggle(HihigramFeatureKeys.APPEARANCE_LIQUID_GLASS,
                LocaleController.getString(R.string.HihigramP2AppearanceLiquidGlass),
                LocaleController.getString(R.string.HihigramP2AppearanceLiquidGlassAbout), false);
        page.numeric(HihigramFeatureKeys.APPEARANCE_LIQUID_GLASS_ANGLE,
                LocaleController.getString(R.string.HihigramP2AppearanceGlassAngle),
                "0-360", "45");
        page.numeric(HihigramFeatureKeys.APPEARANCE_LIQUID_GLASS_INTENSITY,
                LocaleController.getString(R.string.HihigramP2AppearanceGlassIntensity),
                "0-100", "50");

        page.header(LocaleController.getString(R.string.HihigramP2AppearancePlayerHeader));
        page.choice(HihigramFeatureKeys.APPEARANCE_PLAYER_STYLE,
                LocaleController.getString(R.string.HihigramP2AppearancePlayerStyle),
                LocaleController.getString(R.string.HihigramP2AppearancePlayerStyleAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2PlayerStyleClassic),
                        LocaleController.getString(R.string.HihigramP2PlayerStyleCompact),
                        LocaleController.getString(R.string.HihigramP2StyleM3),
                        LocaleController.getString(R.string.HihigramP2StyleGlass)
                },
                new String[]{"classic", "compact", "m3", "glass"}, "classic");
        page.choice(HihigramFeatureKeys.APPEARANCE_PLAYER_CANVAS,
                LocaleController.getString(R.string.HihigramP2AppearancePlayerCanvas),
                LocaleController.getString(R.string.HihigramP2AppearancePlayerCanvasAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2PlayerCanvasOff),
                        LocaleController.getString(R.string.HihigramP2PlayerCanvasBars),
                        LocaleController.getString(R.string.HihigramP2PlayerCanvasWave),
                        LocaleController.getString(R.string.HihigramP2PlayerCanvasParticles)
                },
                new String[]{"off", "bars", "wave", "particles"}, "off");
        page.choice(HihigramFeatureKeys.APPEARANCE_PLAYER_LYRICS_STYLE,
                LocaleController.getString(R.string.HihigramP2AppearanceLyricsStyle),
                LocaleController.getString(R.string.HihigramP2AppearanceLyricsStyleAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2PlayerLyricsClassic),
                        LocaleController.getString(R.string.HihigramP2PlayerLyricsKaraoke)
                },
                new String[]{"classic", "karaoke"}, "classic");

        page.header(LocaleController.getString(R.string.HihigramP2AppearanceBubbleHeader));
        page.choice(HihigramFeatureKeys.APPEARANCE_PROFILE_BUBBLE,
                LocaleController.getString(R.string.HihigramP2AppearanceProfileBubble),
                null,
                new String[]{
                        LocaleController.getString(R.string.HihigramP2StyleOff),
                        LocaleController.getString(R.string.HihigramP2StyleM3),
                        LocaleController.getString(R.string.HihigramP2StyleGlass)
                },
                new String[]{"off", "m3", "glass"}, "off");
        page.choice(HihigramFeatureKeys.APPEARANCE_DRAWER_BUBBLE,
                LocaleController.getString(R.string.HihigramP2AppearanceDrawerBubble),
                null,
                new String[]{
                        LocaleController.getString(R.string.HihigramP2StyleOff),
                        LocaleController.getString(R.string.HihigramP2StyleM3),
                        LocaleController.getString(R.string.HihigramP2StyleGlass)
                },
                new String[]{"off", "m3", "glass"}, "off");
    }
}
