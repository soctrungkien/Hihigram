package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;

import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/**
 * Entry screen for the Hihigram feature suite. Every destination appears once,
 * grouped by purpose; rows deliberately have no ornamental icons.
 */
public class HihigramToolsActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return getString(R.string.HihigramToolsTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(getString(R.string.HihigramToolsInfo));

        page.header(getString(R.string.HihigramToolsGroupAppearance));
        page.action(getString(R.string.HihigramP2AppearanceTitle), null,
                a -> a.presentFragment(new HihigramAppearance2Activity()));
        page.action(getString(R.string.HihigramP2PeerBadgesTitle), null,
                a -> a.presentFragment(new HihigramPeerBadgesActivity()));
        page.action(getString(R.string.HihigramProfileHeaderTitle), null,
                a -> a.presentFragment(new HihigramProfileHeaderActivity()));
        page.action(getString(R.string.HihigramP2ChatRemarksTitle), null,
                a -> a.presentFragment(new HihigramChatRemarksActivity()));
        page.action(getString(R.string.HihigramWallpaperTitle), getString(R.string.HihigramGroupWallpaperAbout),
                a -> a.presentFragment(new HihigramWallpaperActivity()));
        page.action(getString(R.string.HihigramDeclutterTitle), getString(R.string.HihigramGroupDeclutterAbout),
                a -> a.presentFragment(new HihigramDeclutterActivity()));
        page.action(getString(R.string.HihigramMenuEditorTitle), getString(R.string.HihigramGroupMenuEditorAbout),
                a -> a.presentFragment(new HihigramMenuEditorActivity()));

        page.header(getString(R.string.HihigramToolsGroupChats));
        page.action(getString(R.string.HihigramSendUxTitle), getString(R.string.HihigramGroupSendUxAbout),
                a -> a.presentFragment(new HihigramSendUxActivity()));
        page.action(getString(R.string.HihigramForkExtrasTitle), getString(R.string.HihigramForkExtrasInfo),
                a -> a.presentFragment(new HihigramForkExtrasActivity()));
        page.action(getString(R.string.HihigramFiltersTitle), getString(R.string.HihigramGroupFiltersAbout),
                a -> a.presentFragment(new HihigramMessageFiltersActivity()));
        page.action(getString(R.string.HihigramReadingTitle), getString(R.string.HihigramGroupReadingAbout),
                a -> a.presentFragment(new HihigramReadingCheckpointsActivity(UserConfig.selectedAccount)));
        page.action(getString(R.string.HihigramPinnedTitle), getString(R.string.HihigramGroupPinnedAbout),
                a -> a.presentFragment(new HihigramPinnedContentActivity()));
        page.action(getString(R.string.HihigramP2Feed2Title), null,
                a -> a.presentFragment(new HihigramFeed2Activity()));
        page.action(getString(R.string.HihigramReader2Title), null,
                a -> a.presentFragment(new HihigramReader2Activity()));
        page.action(getString(R.string.HihigramMediaPrivacyTitle), getString(R.string.HihigramGroupMediaPrivacyAbout),
                a -> a.presentFragment(new HihigramMediaPrivacyActivity()));
        page.action(getString(R.string.HihigramCameraTitle), getString(R.string.HihigramGroupCameraAbout),
                a -> a.presentFragment(new HihigramCameraActivity()));
        page.action(getString(R.string.HihigramPlayer2Title), null,
                a -> a.presentFragment(new HihigramPlayer2Activity()));
        page.action(getString(R.string.HihigramPipTitle), getString(R.string.HihigramGroupPipAbout),
                a -> a.presentFragment(new HihigramPipPlaybackActivity()));
        page.action(getString(R.string.HihigramInboxTitle), getString(R.string.HihigramGroupInboxAbout),
                a -> a.presentFragment(new HihigramUnifiedInboxActivity()));
        page.action(getString(R.string.HihigramCommunitiesTitle), getString(R.string.HihigramGroupCommunitiesAbout),
                a -> a.presentFragment(new HihigramCommunitiesActivity()));
        page.action(getString(R.string.HihigramAdminToolsTitle), getString(R.string.HihigramGroupAdminAbout),
                a -> a.presentFragment(new HihigramAdminToolsActivity()));
        page.action(getString(R.string.HihigramUtilityToolsTitle), null,
                a -> a.presentFragment(new HihigramUtilityToolsActivity()));
        page.action(getString(R.string.HihigramP2CallRecordTitle), null,
                a -> a.presentFragment(new HihigramCallRecordingActivity()));

        page.header(getString(R.string.HihigramToolsGroupPrivacy));
        page.action(getString(R.string.HihigramPrivacyCenterTitle), getString(R.string.HihigramGroupPrivacyAbout),
                a -> a.presentFragment(new HihigramPrivacyCenterActivity()));
        page.action(getString(R.string.HihigramLinkCleanerTitle), getString(R.string.HihigramGroupLinkCleanerAbout),
                a -> a.presentFragment(new HihigramLinkCleanerActivity()));

        page.header(getString(R.string.HihigramToolsGroupAiVoice));
        page.action(getString(R.string.HihigramAiHubTitle), getString(R.string.HihigramGroupAiHubAbout),
                a -> a.presentFragment(new HihigramAiHubActivity()));
        page.action(getString(R.string.HihigramSpeechTitle), getString(R.string.HihigramGroupSpeechAbout),
                a -> a.presentFragment(new HihigramSpeechActivity()));
        page.action(getString(R.string.HihigramSubtitlesTitle), null,
                a -> a.presentFragment(new HihigramSubtitlesActivity()));

        page.header(getString(R.string.HihigramToolsGroupData));
        page.action(getString(R.string.HihigramVaultTitle), getString(R.string.HihigramGroupVaultAbout),
                a -> a.presentFragment(new HihigramVaultActivity()));
        page.action(getString(R.string.HihigramBackupHubTitle), null,
                a -> a.presentFragment(new HihigramBackupHubActivity()));
        page.action(getString(R.string.HihigramSyncHubTitle), null,
                a -> a.presentFragment(new HihigramSyncHubActivity()));
        page.action(getString(R.string.HihigramP2LocalFirstTitle), null,
                a -> a.presentFragment(new HihigramLocalFirstActivity()));
        page.action(getString(R.string.HihigramMigrationTitle), null,
                a -> a.presentFragment(new HihigramMigrationHubActivity()));
        page.action(getString(R.string.HihigramP2AyuSyncTitle), null,
                a -> a.presentFragment(new HihigramAyuSyncActivity()));

        page.header(getString(R.string.HihigramToolsGroupSystem));
        page.action(getString(R.string.HihigramSystemTweaksTitle), null,
                a -> a.presentFragment(new HihigramSystemTweaksActivity()));
        page.action(getString(R.string.HihigramMiscTweaksTitle), null,
                a -> a.presentFragment(new HihigramMiscTweaksActivity()));
        page.action(getString(R.string.HihigramP2GlyphQsTitle), null,
                a -> a.presentFragment(new HihigramGlyphQsActivity()));
        page.action(getString(R.string.HihigramCommandPaletteTitle), null,
                a -> a.presentFragment(new HihigramCommandPaletteActivity()));
        page.action(getString(R.string.HihigramAutomationTitle), null,
                a -> a.presentFragment(new HihigramAutomationActivity()));
        page.info(getString(R.string.HihigramToolsFooter));
    }
}
