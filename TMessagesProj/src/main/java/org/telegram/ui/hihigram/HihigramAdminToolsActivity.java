package org.telegram.ui.hihigram;

import android.widget.Toast;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramAdminTools;
import org.telegram.messenger.hihigram.HihigramMediaPrivacy;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-6 Admin shortcuts, inline bot rules and external sticker cache. */
public class HihigramAdminToolsActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramAdminToolsTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramAdminToolsInfo));
        page.header(LocaleController.getString(R.string.HihigramAdminToolsAdminHeader));
        page.toggle(HihigramFeatureKeys.DELETE_MESSAGES_ON_MEMBER_REMOVE,
                LocaleController.getString(R.string.HihigramAdminToolsDeleteOnRemove), false);
        page.toggle(HihigramFeatureKeys.QUICK_ADMIN_SHORTCUTS,
                LocaleController.getString(R.string.HihigramAdminToolsQuickShortcuts), false);

        page.header(LocaleController.getString(R.string.HihigramAdminToolsInlineHeader));
        page.toggle(HihigramFeatureKeys.INLINE_BOT_RULES_ENABLED,
                LocaleController.getString(R.string.HihigramAdminToolsInlineEnabled), false);
        page.multiline(HihigramFeatureKeys.INLINE_BOT_BLOCK_LIST,
                LocaleController.getString(R.string.HihigramAdminToolsInlineBlock), null, "");
        page.multiline(HihigramFeatureKeys.INLINE_BOT_ALLOW_LIST,
                LocaleController.getString(R.string.HihigramAdminToolsInlineAllow), null, "");
        page.info(LocaleController.getString(R.string.HihigramAdminToolsInlineInfo));

        page.header(LocaleController.getString(R.string.HihigramAdminToolsCacheHeader));
        page.toggle(HihigramFeatureKeys.EXTERNAL_STICKER_CACHE_ENABLED,
                LocaleController.getString(R.string.HihigramAdminToolsCacheEnabled), false);
        page.numeric(HihigramFeatureKeys.EXTERNAL_STICKER_CACHE_SIZE_MB,
                LocaleController.getString(R.string.HihigramAdminToolsCacheSize), "16-2048", "200");
        page.action(LocaleController.getString(R.string.HihigramAdminToolsCacheStats),
                LocaleController.getString(R.string.HihigramAdminToolsCacheStatsAbout), R.drawable.msg_info, a -> {
                    long bytes = HihigramAdminTools.stickerCacheSizeBytes();
                    toast(a, HihigramMediaPrivacy.formatSize(bytes));
                });
        page.action(LocaleController.getString(R.string.HihigramAdminToolsCacheClear),
                LocaleController.getString(R.string.HihigramAdminToolsCacheClearAbout), R.drawable.msg_delete, a -> {
                    HihigramAdminTools.clearStickerCache();
                    toast(a, a.getString(R.string.HihigramAdminToolsCacheCleared));
                });
        page.action(LocaleController.getString(R.string.HihigramAdminToolsCacheTrim),
                LocaleController.getString(R.string.HihigramAdminToolsCacheTrimAbout), R.drawable.msg_clear, a -> {
                    long removed = HihigramAdminTools.trimStickerCache();
                    toast(a, HihigramMediaPrivacy.formatSize(removed));
                });
    }

    private void toast(HihigramSettingsPageActivity activity, int res) {
        if (activity.getParentActivity() != null) {
            Toast.makeText(activity.getParentActivity(), activity.getString(res), Toast.LENGTH_SHORT).show();
        }
    }

    private void toast(HihigramSettingsPageActivity activity, String text) {
        if (activity.getParentActivity() != null) {
            Toast.makeText(activity.getParentActivity(), text, Toast.LENGTH_SHORT).show();
        }
    }
}
