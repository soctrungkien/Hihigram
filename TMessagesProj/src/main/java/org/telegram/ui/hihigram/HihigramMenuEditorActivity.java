package org.telegram.ui.hihigram;

import android.widget.Toast;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramMenuEditor;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P0-2 Action bar and menu editor. */
public class HihigramMenuEditorActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramMenuEditorTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramMenuEditorInfo));
        page.toggle(HihigramFeatureKeys.MENU_EDITOR_COMPACT,
                LocaleController.getString(R.string.HihigramMenuEditorCompact), false);
        page.toggle(HihigramFeatureKeys.MENU_EDITOR_HAPTIC,
                LocaleController.getString(R.string.HihigramMenuEditorHaptic), false);
        page.header(LocaleController.getString(R.string.HihigramMenuEditorHiddenHeader));
        page.multiline(HihigramFeatureKeys.HIDDEN_CHAT_ACTION_ITEMS,
                LocaleController.getString(R.string.HihigramMenuEditorChatAction), null, "");
        page.multiline(HihigramFeatureKeys.HIDDEN_MESSAGE_MENU_ITEMS,
                LocaleController.getString(R.string.HihigramMenuEditorMessage), null, "");
        page.multiline(HihigramFeatureKeys.HIDDEN_MEDIA_VIEWER_ITEMS,
                LocaleController.getString(R.string.HihigramMenuEditorMediaViewer), null, "");
        page.multiline(HihigramFeatureKeys.HIDDEN_DIALOG_MENU_ITEMS,
                LocaleController.getString(R.string.HihigramMenuEditorDialog), null, "");
        page.info(LocaleController.getString(R.string.HihigramMenuEditorKeysInfo));
        page.header(LocaleController.getString(R.string.HihigramMenuEditorJsonHeader));
        page.multiline(HihigramFeatureKeys.MENU_EDITOR_JSON,
                LocaleController.getString(R.string.HihigramMenuEditorJson), null, "");
        page.action(LocaleController.getString(R.string.HihigramMenuEditorExport),
                LocaleController.getString(R.string.HihigramMenuEditorExportAbout), R.drawable.msg_share, a -> {
                    HihigramPrefs.setString(HihigramFeatureKeys.MENU_EDITOR_JSON, HihigramMenuEditor.exportJson());
                    a.refresh();
                    toast(a, R.string.HihigramMenuEditorExported);
                });
        page.action(LocaleController.getString(R.string.HihigramMenuEditorImport),
                LocaleController.getString(R.string.HihigramMenuEditorImportAbout), R.drawable.msg_settings, a -> {
                    boolean ok = HihigramMenuEditor.importJson(HihigramPrefs.getString(HihigramFeatureKeys.MENU_EDITOR_JSON, ""));
                    a.refresh();
                    toast(a, ok ? R.string.HihigramMenuEditorImported : R.string.HihigramMenuEditorImportFailed);
                });
    }

    private void toast(HihigramSettingsPageActivity activity, int res) {
        if (activity.getParentActivity() != null) {
            Toast.makeText(activity.getParentActivity(), activity.getString(res), Toast.LENGTH_SHORT).show();
        }
    }
}
