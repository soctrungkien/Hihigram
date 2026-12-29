package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;

import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/**
 * Entry screen for the Hihigram P0/P1/P2 feature suite and the 15 new ideas.
 * Every row opens a dedicated group page; every preference is stored in nkmrcfg
 * through HihigramPrefs under a Hihigram-prefixed key.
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

        page.header(getString(R.string.HihigramToolsP2Header));
        page.action(getString(R.string.HihigramP2AppearanceTitle),
                getString(R.string.HihigramP2AppearanceAbout), R.drawable.msg_theme,
                a -> a.presentFragment(new HihigramAppearance2Activity()));
        page.action(getString(R.string.HihigramP2PeerBadgesTitle),
                getString(R.string.HihigramP2PeerBadgesAbout), R.drawable.msg_sticker,
                a -> a.presentFragment(new HihigramPeerBadgesActivity()));
        page.action(getString(R.string.HihigramP2ChatRemarksTitle),
                getString(R.string.HihigramP2ChatRemarksAbout), R.drawable.msg_edit,
                a -> a.presentFragment(new HihigramChatRemarksActivity()));
        page.action(getString(R.string.HihigramP2LocalFirstTitle),
                getString(R.string.HihigramP2LocalFirstAbout), R.drawable.msg_saved,
                a -> a.presentFragment(new HihigramLocalFirstActivity()));
        page.action(getString(R.string.HihigramP2AyuSyncTitle),
                getString(R.string.HihigramP2AyuSyncAbout), R.drawable.msg_settings,
                a -> a.presentFragment(new HihigramAyuSyncActivity()));
        page.action(getString(R.string.HihigramP2CallRecordTitle),
                getString(R.string.HihigramP2CallRecordAbout), R.drawable.msg_voice_pip,
                a -> a.presentFragment(new HihigramCallRecordingActivity()));
        page.action(getString(R.string.HihigramP2GlyphQsTitle),
                getString(R.string.HihigramP2GlyphQsAbout), R.drawable.msg_notifications,
                a -> a.presentFragment(new HihigramGlyphQsActivity()));
        page.action(getString(R.string.HihigramP2Feed2Title),
                getString(R.string.HihigramP2Feed2About), R.drawable.msg_channel,
                a -> a.presentFragment(new HihigramFeed2Activity()));
        page.action(getString(R.string.HihigramP2BackupHubTitle),
                getString(R.string.HihigramP2BackupHubAbout), R.drawable.msg_saved,
                a -> a.presentFragment(new HihigramBackupHubActivity()));
        page.action(getString(R.string.HihigramP2UtilityTitle),
                getString(R.string.HihigramP2UtilityAbout), R.drawable.msg_settings,
                a -> a.presentFragment(new HihigramUtilityToolsActivity()));
        page.action(getString(R.string.HihigramP2ProfileHeaderTitle),
                getString(R.string.HihigramP2ProfileHeaderAbout), R.drawable.msg_info,
                a -> a.presentFragment(new HihigramProfileHeaderActivity()));
        page.action(getString(R.string.HihigramP2SystemTweaksTitle),
                getString(R.string.HihigramP2SystemTweaksAbout), R.drawable.msg_settings,
                a -> a.presentFragment(new HihigramSystemTweaksActivity()));
        page.action(getString(R.string.HihigramP2MiscTweaksTitle),
                getString(R.string.HihigramP2MiscTweaksAbout), R.drawable.msg_edit,
                a -> a.presentFragment(new HihigramMiscTweaksActivity()));

        page.header(getString(R.string.HihigramToolsIdeasHeader));
        page.action(getString(R.string.HihigramIdeaUnifiedPrivacyTitle),
                getString(R.string.HihigramIdeaUnifiedPrivacyAbout), R.drawable.msg_secret,
                a -> a.presentFragment(new HihigramPrivacyCenterActivity()));
        page.action(getString(R.string.HihigramIdeaDeclutterStudioTitle),
                getString(R.string.HihigramIdeaDeclutterStudioAbout), R.drawable.msg_settings,
                a -> a.presentFragment(new HihigramDeclutterActivity()));
        page.action(getString(R.string.HihigramIdeaAiHubTitle),
                getString(R.string.HihigramIdeaAiHubAbout), R.drawable.ai_chat,
                a -> a.presentFragment(new HihigramAiHubActivity()));
        page.action(getString(R.string.HihigramIdeaAutomationTitle),
                getString(R.string.HihigramIdeaAutomationAbout), R.drawable.msg_settings,
                a -> a.presentFragment(new HihigramAutomationActivity()));
        page.action(getString(R.string.HihigramIdeaReader2Title),
                getString(R.string.HihigramIdeaReader2About), R.drawable.msg_channel,
                a -> a.presentFragment(new HihigramReader2Activity()));
        page.action(getString(R.string.HihigramIdeaSyncHubTitle),
                getString(R.string.HihigramIdeaSyncHubAbout), R.drawable.msg_saved,
                a -> a.presentFragment(new HihigramSyncHubActivity()));
        page.action(getString(R.string.HihigramIdeaLinkShieldTitle),
                getString(R.string.HihigramIdeaLinkShieldAbout), R.drawable.msg_link,
                a -> a.presentFragment(new HihigramLinkCleanerActivity()));
        page.action(getString(R.string.HihigramIdeaPlayer2Title),
                getString(R.string.HihigramIdeaPlayer2About), R.drawable.msg_voice_pip,
                a -> a.presentFragment(new HihigramPlayer2Activity()));
        page.action(getString(R.string.HihigramIdeaLocalFirstTitle),
                getString(R.string.HihigramIdeaLocalFirstAbout), R.drawable.msg_saved,
                a -> a.presentFragment(new HihigramLocalFirstActivity()));
        page.action(getString(R.string.HihigramIdeaCamera2Title),
                getString(R.string.HihigramIdeaCamera2About), R.drawable.camera,
                a -> a.presentFragment(new HihigramCameraActivity()));
        page.action(getString(R.string.HihigramIdeaMenuEditorTitle),
                getString(R.string.HihigramIdeaMenuEditorAbout), R.drawable.msg_edit,
                a -> a.presentFragment(new HihigramMenuEditorActivity()));
        page.action(getString(R.string.HihigramIdeaSpeechSubtitlesTitle),
                getString(R.string.HihigramIdeaSpeechSubtitlesAbout), R.drawable.msg_voice_pip,
                a -> a.presentFragment(new HihigramSubtitlesActivity()));
        page.action(getString(R.string.HihigramIdeaCommandPaletteTitle),
                getString(R.string.HihigramIdeaCommandPaletteAbout), R.drawable.msg_settings,
                a -> a.presentFragment(new HihigramCommandPaletteActivity()));
        page.action(getString(R.string.HihigramIdeaMigrationHubTitle),
                getString(R.string.HihigramIdeaMigrationHubAbout), R.drawable.msg_saved,
                a -> a.presentFragment(new HihigramMigrationHubActivity()));
        page.info(getString(R.string.HihigramToolsFooter));
    }
}
