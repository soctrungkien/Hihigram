package org.telegram.ui.hihigram;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramLinkCleaner;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P0-4 Link cleaner / tracking strip / ad rules. */
public class HihigramLinkCleanerActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramLinkCleanerTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramLinkCleanerInfo));
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_ENABLED,
                LocaleController.getString(R.string.HihigramLinkCleanerEnabled), false);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_ON_OPEN,
                LocaleController.getString(R.string.HihigramLinkCleanerOnOpen), true);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_ON_PASTE,
                LocaleController.getString(R.string.HihigramLinkCleanerOnPaste), false);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_RESOLVE_SHORT,
                LocaleController.getString(R.string.HihigramLinkCleanerResolveShort), false);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_BLOCK_ADS,
                LocaleController.getString(R.string.HihigramLinkCleanerBlockAds), false);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_LOG,
                LocaleController.getString(R.string.HihigramLinkCleanerLog), false);
        page.multiline(HihigramFeatureKeys.LINK_CLEANER_CUSTOM_RULES,
                LocaleController.getString(R.string.HihigramLinkCleanerRules),
                LocaleController.getString(R.string.HihigramLinkCleanerRulesHint), "");
        page.header(LocaleController.getString(R.string.HihigramLinkCleanerActionsHeader));
        page.action(LocaleController.getString(R.string.HihigramLinkCleanerCleanClipboard),
                LocaleController.getString(R.string.HihigramLinkCleanerCleanClipboardAbout), R.drawable.msg_link, a -> {
                    if (a.getParentActivity() == null) {
                        return;
                    }
                    ClipboardManager clipboard = (ClipboardManager) a.getParentActivity().getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard == null || !clipboard.hasPrimaryClip() || clipboard.getPrimaryClip() == null || clipboard.getPrimaryClip().getItemCount() == 0) {
                        toast(a, R.string.HihigramLinkCleanerClipboardEmpty);
                        return;
                    }
                    CharSequence raw = clipboard.getPrimaryClip().getItemAt(0).coerceToText(a.getParentActivity());
                    String cleaned = HihigramLinkCleaner.cleanForPaste(raw == null ? "" : raw.toString());
                    if (cleaned == null) {
                        toast(a, R.string.HihigramLinkCleanerBlocked);
                        return;
                    }
                    clipboard.setPrimaryClip(ClipData.newPlainText("url", cleaned));
                    toast(a, R.string.HihigramLinkCleanerClipboardDone);
                });
        page.action(LocaleController.getString(R.string.HihigramLinkCleanerShowLog),
                LocaleController.getString(R.string.HihigramLinkCleanerShowLogAbout), R.drawable.msg_info, a -> {
                    String log = HihigramLinkCleaner.recentLog();
                    if (log == null || log.trim().isEmpty()) {
                        toast(a, R.string.HihigramLinkCleanerLogEmpty);
                    } else {
                        toast(a, R.string.HihigramLinkCleanerLogHeader);
                    }
                });
    }

    private void toast(HihigramSettingsPageActivity activity, int res) {
        if (activity.getParentActivity() != null) {
            Toast.makeText(activity.getParentActivity(), activity.getString(res), Toast.LENGTH_SHORT).show();
        }
    }
}
