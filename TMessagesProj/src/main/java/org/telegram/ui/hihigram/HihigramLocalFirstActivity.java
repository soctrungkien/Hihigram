package org.telegram.ui.hihigram;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramLocalFirst;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/**
 * P2-5 Local overrides + new idea 10 Local-first layer. Everything on this page
 * is local-only, clearly labelled, and never synced to Telegram servers.
 */
public class HihigramLocalFirstActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2LocalFirstTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramP2LocalFirstInfo));
        page.info(LocaleController.getString(R.string.HihigramP2LocalFirstWarning));
        page.toggle(HihigramFeatureKeys.LOCAL_FIRST_ENABLED,
                LocaleController.getString(R.string.HihigramP2LocalFirstEnabled), true);
        page.toggle(HihigramFeatureKeys.LOCAL_FIRST_WARN_SYNC,
                LocaleController.getString(R.string.HihigramP2LocalFirstWarnSync), true);
        page.multiline(HihigramFeatureKeys.LOCAL_FIRST_NOTE,
                LocaleController.getString(R.string.HihigramP2LocalFirstNote),
                LocaleController.getString(R.string.HihigramP2LocalFirstNoteAbout), "");
        page.header(LocaleController.getString(R.string.HihigramP2LocalFirstChatsHeader));
        page.toggle(HihigramFeatureKeys.LOCAL_UNLIMITED_FOLDERS,
                LocaleController.getString(R.string.HihigramP2LocalFirstFolders), false);
        page.multiline(HihigramFeatureKeys.LOCAL_PINNED_CHATS,
                LocaleController.getString(R.string.HihigramP2LocalFirstPinned),
                LocaleController.getString(R.string.HihigramP2LocalFirstPinnedAbout), "");
        page.text(HihigramFeatureKeys.LOCAL_FOLDER_ORDER,
                LocaleController.getString(R.string.HihigramP2LocalFirstFolderOrder),
                LocaleController.getString(R.string.HihigramP2LocalFirstFolderOrderAbout), "");
        page.text(HihigramFeatureKeys.LOCAL_FOLDER_TAGS,
                LocaleController.getString(R.string.HihigramP2LocalFirstFolderTags),
                LocaleController.getString(R.string.HihigramP2LocalFirstFolderTagsAbout), "");
        page.multiline(HihigramFeatureKeys.LOCAL_FAVED_STICKERS,
                LocaleController.getString(R.string.HihigramP2LocalFirstFavStickers),
                LocaleController.getString(R.string.HihigramP2LocalFirstFavStickersAbout), "");
        page.header(LocaleController.getString(R.string.HihigramP2LocalFirstExtrasHeader));
        page.toggle(HihigramFeatureKeys.LOCAL_PREMIUM_OVERRIDE,
                LocaleController.getString(R.string.HihigramP2LocalFirstPremium),
                LocaleController.getString(R.string.HihigramP2LocalFirstPremiumAbout), false);
        page.text(HihigramFeatureKeys.LOCAL_STARS_BALANCE,
                LocaleController.getString(R.string.HihigramP2LocalFirstStars),
                LocaleController.getString(R.string.HihigramP2LocalFirstStarsAbout), "0");
        page.multiline(HihigramFeatureKeys.LOCAL_INLINE_RULES,
                LocaleController.getString(R.string.HihigramP2LocalFirstInlineRules),
                LocaleController.getString(R.string.HihigramP2LocalFirstInlineRulesAbout), "");
        page.header(LocaleController.getString(R.string.HihigramP2LocalFirstBackupHeader));
        page.action(LocaleController.getString(R.string.HihigramP2LocalFirstExport), LocaleController.getString(R.string.HihigramP2LocalFirstExportAbout), a -> {
                    AndroidUtilities.addToClipboard(HihigramLocalFirst.exportJson());
                    toast(R.string.HihigramP2LocalFirstExported);
                });
        page.action(LocaleController.getString(R.string.HihigramP2LocalFirstImport), LocaleController.getString(R.string.HihigramP2LocalFirstImportAbout), a -> importFromClipboard());
    }

    private void importFromClipboard() {
        if (getParentActivity() == null) {
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) getParentActivity()
                .getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip() || clipboard.getPrimaryClip() == null
                || clipboard.getPrimaryClip().getItemCount() == 0) {
            toast(R.string.HihigramP2LocalFirstClipboardEmpty);
            return;
        }
        CharSequence text = clipboard.getPrimaryClip().getItemAt(0).coerceToText(getParentActivity());
        boolean ok = HihigramLocalFirst.importJson(text == null ? "" : text.toString());
        rebuild();
        toast(ok ? R.string.HihigramP2LocalFirstImported : R.string.HihigramP2LocalFirstImportFailed);
    }
}
