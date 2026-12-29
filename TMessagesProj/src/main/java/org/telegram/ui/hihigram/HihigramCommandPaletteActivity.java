package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramCommandPalette;

import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** New idea 14: Command Palette / Quick Actions settings and runner. */
public class HihigramCommandPaletteActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramCommandPaletteTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramCommandPaletteInfo));
        page.toggle(HihigramFeatureKeys.CMDPAL_ENABLED,
                LocaleController.getString(R.string.HihigramCommandPaletteEnabled),
                LocaleController.getString(R.string.HihigramCommandPaletteEnabledAbout), true);
        page.text(HihigramFeatureKeys.CMDPAL_SHORTCUT,
                LocaleController.getString(R.string.HihigramCommandPaletteShortcut),
                LocaleController.getString(R.string.HihigramCommandPaletteShortcutAbout), "");
        page.toggle(HihigramFeatureKeys.CMDPAL_TILE,
                LocaleController.getString(R.string.HihigramCommandPaletteTile),
                LocaleController.getString(R.string.HihigramCommandPaletteTileAbout), false);
        page.toggle(HihigramFeatureKeys.CMDPAL_ANONYMOUS,
                LocaleController.getString(R.string.HihigramCommandPaletteAnonymous),
                LocaleController.getString(R.string.HihigramCommandPaletteAnonymousAbout), false);
        page.multiline(HihigramFeatureKeys.CMDPAL_ACTIONS,
                LocaleController.getString(R.string.HihigramCommandPaletteActions),
                LocaleController.getString(R.string.HihigramCommandPaletteActionsAbout), "");

        List<HihigramCommandPalette.Command> commands = HihigramCommandPalette.commands();
        page.info(LocaleController.formatString(R.string.HihigramCommandPaletteCommandCount,
                commands.size()));
        List<Integer> recent = HihigramCommandPalette.recent();
        StringBuilder recentText = new StringBuilder();
        for (Integer id : recent) {
            if (recentText.length() > 0) {
                recentText.append(", ");
            }
            recentText.append(id);
        }
        page.info(LocaleController.formatString(R.string.HihigramCommandPaletteRecent,
                recentText.length() == 0 ? "-" : recentText.toString()));
        page.header(LocaleController.getString(R.string.HihigramCommandPaletteCommandsHeader));
        for (HihigramCommandPalette.Command command : commands) {
            page.action(LocaleController.getString(command.titleRes),
                    LocaleController.formatString(R.string.HihigramCommandPaletteCommandId, command.id),
                    command.iconRes, a -> runCommand(command.id));
        }
    }

    private void runCommand(int actionId) {
        boolean ran = HihigramCommandPalette.execute(getParentActivity(), actionId);
        toast(ran ? R.string.HihigramCommandPaletteRan : R.string.HihigramCommandPaletteUnavailable);
        rebuild();
    }
}
