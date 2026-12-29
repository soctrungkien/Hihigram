package org.telegram.ui.hihigram;

import android.content.ClipboardManager;
import android.content.Context;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.hihigram.HihigramMigrationHub;

import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** New idea 15: Migration Hub for config bundles and Ayu database merge. */
public class HihigramMigrationHubActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramMigrationTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramMigrationInfo));
        page.info(LocaleController.formatString(R.string.HihigramMigrationResult,
                HihigramPrefs.getString(HihigramFeatureKeys.MIGRATION_LAST_RESULT, "-")));

        page.header(LocaleController.getString(R.string.HihigramMigrationSourceHeader));
        page.choice(HihigramFeatureKeys.MIGRATION_SOURCE,
                LocaleController.getString(R.string.HihigramMigrationSource),
                LocaleController.getString(R.string.HihigramMigrationSourceAbout),
                new String[]{"Octo", "ExteraGram", "AyuGram", "Hihigram"},
                new String[]{HihigramMigrationHub.SOURCE_OCTO, HihigramMigrationHub.SOURCE_EXTERA,
                        HihigramMigrationHub.SOURCE_AYU, HihigramMigrationHub.SOURCE_HIHIGRAM},
                HihigramMigrationHub.SOURCE_HIHIGRAM);
        page.toggle(HihigramFeatureKeys.MIGRATION_VERSION_CHECK,
                LocaleController.getString(R.string.HihigramMigrationVersionCheck), true);
        page.toggle(HihigramFeatureKeys.MIGRATION_DRY_RUN,
                LocaleController.getString(R.string.HihigramMigrationDryRun), true);
        page.toggle(HihigramFeatureKeys.MIGRATION_AUTO_BACKUP,
                LocaleController.getString(R.string.HihigramMigrationAutoBackup), true);

        page.header(LocaleController.getString(R.string.HihigramMigrationBundleHeader));
        page.action(LocaleController.getString(R.string.HihigramMigrationExport),
                LocaleController.getString(R.string.HihigramMigrationExportAbout), R.drawable.msg_share,
                a -> {
                    String bundle = HihigramMigrationHub.exportBundle();
                    if (bundle.isEmpty()) {
                        toast(R.string.HihigramMigrationExportFailed);
                        return;
                    }
                    AndroidUtilities.addToClipboard(bundle);
                    rebuild();
                    toast(R.string.HihigramMigrationExported);
                });
        page.action(LocaleController.getString(R.string.HihigramMigrationImport),
                LocaleController.getString(R.string.HihigramMigrationImportAbout), R.drawable.msg_saved,
                a -> promptText(getString(R.string.HihigramMigrationImport), clipboardText(), true, value -> {
                    boolean ok = HihigramMigrationHub.importBundle(value);
                    rebuild();
                    toast(ok ? R.string.HihigramMigrationImported : R.string.HihigramMigrationImportFailed);
                }));
        page.action(LocaleController.getString(R.string.HihigramMigrationRollback),
                LocaleController.getString(R.string.HihigramMigrationRollbackAbout), R.drawable.msg_delete,
                a -> {
                    boolean ok = HihigramMigrationHub.rollbackLastMigration();
                    rebuild();
                    toast(ok ? R.string.HihigramMigrationRollbackDone
                            : R.string.HihigramMigrationRollbackFailed);
                });

        page.header(LocaleController.getString(R.string.HihigramMigrationAyuHeader));
        page.text(HihigramFeatureKeys.MIGRATION_AYU_DB_PATH,
                LocaleController.getString(R.string.HihigramMigrationAyuPath),
                LocaleController.getString(R.string.HihigramMigrationAyuPathAbout), "");
        page.action(LocaleController.getString(R.string.HihigramMigrationAyuSuggest),
                LocaleController.getString(R.string.HihigramMigrationAyuSuggestAbout), R.drawable.msg_info,
                a -> showSuggestions());
        page.action(LocaleController.getString(R.string.HihigramMigrationAyuInspect),
                LocaleController.getString(R.string.HihigramMigrationAyuInspectAbout), R.drawable.msg_info,
                a -> {
                    HihigramMigrationHub.MergeReport report = HihigramMigrationHub.inspectAyuDb(
                            HihigramPrefs.getString(HihigramFeatureKeys.MIGRATION_AYU_DB_PATH, ""));
                    showMessage(LocaleController.getString(R.string.HihigramMigrationAyuInspect), report.message);
                });
        page.action(LocaleController.getString(R.string.HihigramMigrationAyuMerge),
                LocaleController.getString(R.string.HihigramMigrationAyuMergeAbout), R.drawable.msg_settings,
                a -> {
                    final String path = HihigramPrefs.getString(HihigramFeatureKeys.MIGRATION_AYU_DB_PATH, "");
                    toast(R.string.HihigramMigrationAyuMergeStarted);
                    Utilities.globalQueue.postRunnable(() -> {
                        int merged = HihigramMigrationHub.mergeAyuDb(path);
                        AndroidUtilities.runOnUIThread(() -> {
                            if (getParentActivity() == null) {
                                return;
                            }
                            rebuild();
                            toast(LocaleController.formatString(R.string.HihigramMigrationAyuMergeDone, merged));
                        });
                    });
                });
    }

    private String clipboardText() {
        if (getParentActivity() == null) {
            return "";
        }
        ClipboardManager clipboard = (ClipboardManager) getParentActivity()
                .getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip() || clipboard.getPrimaryClip() == null
                || clipboard.getPrimaryClip().getItemCount() == 0) {
            return "";
        }
        CharSequence text = clipboard.getPrimaryClip().getItemAt(0).coerceToText(getParentActivity());
        return text == null ? "" : text.toString();
    }

    private void showSuggestions() {
        List<String> paths = HihigramMigrationHub.suggestedAyuPaths();
        if (paths.isEmpty()) {
            showMessage(LocaleController.getString(R.string.HihigramMigrationAyuSuggest),
                    LocaleController.getString(R.string.HihigramMigrationAyuSuggestEmpty));
            return;
        }
        StringBuilder builder = new StringBuilder();
        for (String path : paths) {
            builder.append(path).append('\n');
        }
        showMessage(LocaleController.getString(R.string.HihigramMigrationAyuSuggest), builder.toString().trim());
    }
}
