package org.telegram.ui.hihigram;

import android.content.ComponentName;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramGlyph;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-8 Glyph notifications and Quick Settings tile options. */
public class HihigramGlyphQsActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2GlyphQsTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramP2GlyphQsInfo));
        page.toggle(HihigramFeatureKeys.GLYPH_NOTIFICATIONS_ENABLED,
                LocaleController.getString(R.string.HihigramP2GlyphEnabled),
                LocaleController.getString(R.string.HihigramP2GlyphEnabledAbout), false);
        page.choice(HihigramFeatureKeys.GLYPH_PATTERN,
                LocaleController.getString(R.string.HihigramP2GlyphPattern),
                LocaleController.getString(R.string.HihigramP2GlyphPatternAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramGlyphPatternPulse),
                        LocaleController.getString(R.string.HihigramGlyphPatternWave),
                        LocaleController.getString(R.string.HihigramGlyphPatternSolid),
                        LocaleController.getString(R.string.HihigramGlyphPatternOff)
                },
                new String[]{"pulse", "wave", "solid", "off"}, "pulse");
        page.text(HihigramFeatureKeys.GLYPH_ACCENT_COLOR,
                LocaleController.getString(R.string.HihigramP2GlyphAccent),
                LocaleController.getString(R.string.HihigramP2GlyphAccentAbout), "#3390EC");
        page.action(LocaleController.getString(R.string.HihigramP2GlyphPreview), LocaleController.getString(R.string.HihigramP2GlyphPreviewAbout), a -> {
                    int color = HihigramGlyph.accentColor();
                    String text = LocaleController.formatString(R.string.HihigramP2GlyphPreviewResult,
                            HihigramGlyph.pattern(), color == 0 ? "invalid" : String.format("#%06X", 0xFFFFFF & color));
                    showMessage(LocaleController.getString(R.string.HihigramP2GlyphPreview), text);
                });

        page.header(LocaleController.getString(R.string.HihigramP2QsHeader));
        page.toggle(HihigramFeatureKeys.QS_TILE_ENABLED,
                LocaleController.getString(R.string.HihigramP2QsEnabled),
                LocaleController.getString(R.string.HihigramP2QsEnabledAbout), true);
        page.toggle(HihigramFeatureKeys.QS_TILE_PROXY,
                LocaleController.getString(R.string.HihigramP2QsProxy),
                LocaleController.getString(R.string.HihigramP2QsProxyAbout), false);
        page.toggle(HihigramFeatureKeys.QS_TILE_GHOST,
                LocaleController.getString(R.string.HihigramP2QsGhost),
                LocaleController.getString(R.string.HihigramP2QsGhostAbout), false);
        page.toggle(HihigramFeatureKeys.QS_TILE_ANONYMOUS,
                LocaleController.getString(R.string.HihigramP2QsAnonymous),
                LocaleController.getString(R.string.HihigramP2QsAnonymousAbout), false);
        page.action(LocaleController.getString(R.string.HihigramP2QsRequest), LocaleController.getString(R.string.HihigramP2QsRequestAbout), a -> {
                    try {
                        android.service.quicksettings.TileService.requestListeningState(
                                a.getParentActivity(),
                                new ComponentName(a.getParentActivity(), HihigramQuickTileService.class));
                        toast(R.string.HihigramP2QsRequested);
                    } catch (Throwable t) {
                        toast(t.getMessage() == null ? getString(R.string.HihigramP2QsUnavailable) : t.getMessage());
                    }
                });
    }
}
