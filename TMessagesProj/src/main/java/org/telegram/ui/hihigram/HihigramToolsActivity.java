package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.hihigram.HihigramAdminToolsActivity;
import org.telegram.ui.hihigram.HihigramAiHubActivity;
import org.telegram.ui.hihigram.HihigramCameraActivity;
import org.telegram.ui.hihigram.HihigramCommunitiesActivity;
import org.telegram.ui.hihigram.HihigramDeclutterActivity;
import org.telegram.ui.hihigram.HihigramLinkCleanerActivity;
import org.telegram.ui.hihigram.HihigramMediaPrivacyActivity;
import org.telegram.ui.hihigram.HihigramMenuEditorActivity;
import org.telegram.ui.hihigram.HihigramMessageFiltersActivity;
import org.telegram.ui.hihigram.HihigramPinnedContentActivity;
import org.telegram.ui.hihigram.HihigramPipPlaybackActivity;
import org.telegram.ui.hihigram.HihigramPrivacyCenterActivity;
import org.telegram.ui.hihigram.HihigramReadingCheckpointsActivity;
import org.telegram.ui.hihigram.HihigramSendUxActivity;
import org.telegram.ui.hihigram.HihigramSpeechActivity;
import org.telegram.ui.hihigram.HihigramUnifiedInboxActivity;
import org.telegram.ui.hihigram.HihigramVaultActivity;
import org.telegram.ui.hihigram.HihigramWallpaperActivity;

import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/**
 * Entry screen for the P0/P1 feature suite. Each row opens a dedicated group
 * page; every preference is persisted in nkmrcfg through HihigramPrefs.
 */
public class HihigramToolsActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return getString(R.string.HihigramToolsTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(getString(R.string.HihigramToolsInfo));
        page.header(getString(R.string.HihigramToolsP0Header));
        page.action(getString(R.string.HihigramGroupDeclutterTitle),
                getString(R.string.HihigramGroupDeclutterAbout),
                R.drawable.msg_settings,
                a -> a.presentFragment(new HihigramDeclutterActivity()));
        page.action(getString(R.string.HihigramGroupMenuEditorTitle),
                getString(R.string.HihigramGroupMenuEditorAbout),
                R.drawable.msg_edit,
                a -> a.presentFragment(new HihigramMenuEditorActivity()));
        page.action(getString(R.string.HihigramGroupReadingTitle),
                getString(R.string.HihigramGroupReadingAbout),
                R.drawable.msg_saved,
                a -> a.presentFragment(new HihigramReadingCheckpointsActivity(UserConfig.selectedAccount)));
        page.action(getString(R.string.HihigramGroupLinkCleanerTitle),
                getString(R.string.HihigramGroupLinkCleanerAbout),
                R.drawable.msg_link,
                a -> a.presentFragment(new HihigramLinkCleanerActivity()));
        page.action(getString(R.string.HihigramGroupAiHubTitle),
                getString(R.string.HihigramGroupAiHubAbout),
                R.drawable.ai_chat,
                a -> a.presentFragment(new HihigramAiHubActivity()));
        page.action(getString(R.string.HihigramGroupSendUxTitle),
                getString(R.string.HihigramGroupSendUxAbout),
                R.drawable.msg_send,
                a -> a.presentFragment(new HihigramSendUxActivity()));
        page.action(getString(R.string.HihigramGroupPrivacyTitle),
                getString(R.string.HihigramGroupPrivacyAbout),
                R.drawable.msg_secret,
                a -> a.presentFragment(new HihigramPrivacyCenterActivity()));
        page.header(getString(R.string.HihigramToolsP1Header));
        page.action(getString(R.string.HihigramGroupFiltersTitle),
                getString(R.string.HihigramGroupFiltersAbout),
                R.drawable.msg_filter,
                a -> a.presentFragment(new HihigramMessageFiltersActivity()));
        page.action(getString(R.string.HihigramGroupVaultTitle),
                getString(R.string.HihigramGroupVaultAbout),
                R.drawable.msg_saved,
                a -> a.presentFragment(new HihigramVaultActivity()));
        page.action(getString(R.string.HihigramGroupPinnedTitle),
                getString(R.string.HihigramGroupPinnedAbout),
                R.drawable.msg_sticker,
                a -> a.presentFragment(new HihigramPinnedContentActivity()));
        page.action(getString(R.string.HihigramGroupSpeechTitle),
                getString(R.string.HihigramGroupSpeechAbout),
                R.drawable.msg_voice_pip,
                a -> a.presentFragment(new HihigramSpeechActivity()));
        page.action(getString(R.string.HihigramGroupAdminTitle),
                getString(R.string.HihigramGroupAdminAbout),
                R.drawable.msg_admins,
                a -> a.presentFragment(new HihigramAdminToolsActivity()));
        page.action(getString(R.string.HihigramGroupMediaPrivacyTitle),
                getString(R.string.HihigramGroupMediaPrivacyAbout),
                R.drawable.msg_gallery,
                a -> a.presentFragment(new HihigramMediaPrivacyActivity()));
        page.action(getString(R.string.HihigramGroupWallpaperTitle),
                getString(R.string.HihigramGroupWallpaperAbout),
                R.drawable.menu_feature_wallpaper,
                a -> a.presentFragment(new HihigramWallpaperActivity()));
        page.action(getString(R.string.HihigramGroupCameraTitle),
                getString(R.string.HihigramGroupCameraAbout),
                R.drawable.camera,
                a -> a.presentFragment(new HihigramCameraActivity()));
        page.action(getString(R.string.HihigramGroupPipTitle),
                getString(R.string.HihigramGroupPipAbout),
                R.drawable.pip_play_large,
                a -> a.presentFragment(new HihigramPipPlaybackActivity()));
        page.action(getString(R.string.HihigramGroupInboxTitle),
                getString(R.string.HihigramGroupInboxAbout),
                R.drawable.msg_discussion,
                a -> a.presentFragment(new HihigramUnifiedInboxActivity()));
        page.action(getString(R.string.HihigramGroupCommunitiesTitle),
                getString(R.string.HihigramGroupCommunitiesAbout),
                R.drawable.msg_groups,
                a -> a.presentFragment(new HihigramCommunitiesActivity()));
        page.info(getString(R.string.HihigramToolsFooter));
    }
}
