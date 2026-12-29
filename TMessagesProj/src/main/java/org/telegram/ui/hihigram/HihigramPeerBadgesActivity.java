package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramPeerBadges;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** Peer badges: custom local badge plus individual toggles for every app badge. */
public class HihigramPeerBadgesActivity extends HihigramSettingsPageActivity {

    private static final int[] BADGE_BITS = {
            HihigramPeerBadges.BADGE_PREMIUM,
            HihigramPeerBadges.BADGE_VERIFIED,
            HihigramPeerBadges.BADGE_BOT,
            HihigramPeerBadges.BADGE_ADMIN,
            HihigramPeerBadges.BADGE_FOUNDER,
            HihigramPeerBadges.BADGE_CONTACT,
            HihigramPeerBadges.BADGE_ONLINE
    };

    private static final int[] BADGE_LABELS = {
            R.string.HihigramP2PeerBadgePremium,
            R.string.HihigramP2PeerBadgeVerified,
            R.string.HihigramP2PeerBadgeBot,
            R.string.HihigramP2PeerBadgeAdmin,
            R.string.HihigramP2PeerBadgeFounder,
            R.string.HihigramP2PeerBadgeContact,
            R.string.HihigramP2PeerBadgeOnline
    };

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2PeerBadgesTitle);
    }

    private String surfaceLabel(String value) {
        if (HihigramPeerBadges.SURFACE_PROFILE.equals(value)) {
            return getString(R.string.HihigramBadgeSurfaceProfile);
        }
        if (HihigramPeerBadges.SURFACE_BOTH.equals(value)) {
            return getString(R.string.HihigramBadgeSurfaceBoth);
        }
        return getString(R.string.HihigramBadgeSurfaceAvatar);
    }

    private String[] surfaceLabels() {
        return new String[]{
                getString(R.string.HihigramBadgeSurfaceAvatar),
                getString(R.string.HihigramBadgeSurfaceProfile),
                getString(R.string.HihigramBadgeSurfaceBoth)
        };
    }

    private String colorLabel(String value) {
        if (HihigramPeerBadges.COLOR_GREEN.equals(value)) {
            return getString(R.string.HihigramLocalBadgeColorGreen);
        }
        if (HihigramPeerBadges.COLOR_ORANGE.equals(value)) {
            return getString(R.string.HihigramLocalBadgeColorOrange);
        }
        if (HihigramPeerBadges.COLOR_RED.equals(value)) {
            return getString(R.string.HihigramLocalBadgeColorRed);
        }
        if (HihigramPeerBadges.COLOR_PURPLE.equals(value)) {
            return getString(R.string.HihigramLocalBadgeColorPurple);
        }
        if (HihigramPeerBadges.COLOR_PINK.equals(value)) {
            return getString(R.string.HihigramLocalBadgeColorPink);
        }
        if (HihigramPeerBadges.COLOR_GOLD.equals(value)) {
            return getString(R.string.HihigramLocalBadgeColorGold);
        }
        return getString(R.string.HihigramLocalBadgeColorBlue);
    }

    private static final String[] SURFACE_VALUES = {
            HihigramPeerBadges.SURFACE_AVATAR,
            HihigramPeerBadges.SURFACE_PROFILE,
            HihigramPeerBadges.SURFACE_BOTH
    };

    @Override
    protected void configure(PageBuilder page) {
        page.header(getString(R.string.HihigramLocalBadgeHeader));
        page.toggle(HihigramFeatureKeys.LOCAL_BADGE_ENABLED,
                getString(R.string.HihigramLocalBadgeEnabled),
                getString(R.string.HihigramLocalBadgeEnabledAbout), false);
        page.choice(HihigramFeatureKeys.LOCAL_BADGE_SURFACE,
                getString(R.string.HihigramLocalBadgeSurface),
                getString(R.string.HihigramLocalBadgeSurfaceAbout),
                surfaceLabels(), SURFACE_VALUES, HihigramPeerBadges.SURFACE_BOTH);
        page.choice(HihigramFeatureKeys.LOCAL_BADGE_PRESET,
                getString(R.string.HihigramLocalBadgePreset),
                getString(R.string.HihigramLocalBadgePresetAbout),
                new String[]{
                        getString(R.string.HihigramLocalBadgePresetStar),
                        getString(R.string.HihigramLocalBadgePresetCrown),
                        getString(R.string.HihigramLocalBadgePresetHeart),
                        getString(R.string.HihigramLocalBadgePresetBolt),
                        getString(R.string.HihigramLocalBadgePresetCheck),
                        getString(R.string.HihigramLocalBadgePresetGem)
                },
                new String[]{
                        HihigramPeerBadges.PRESET_STAR,
                        HihigramPeerBadges.PRESET_CROWN,
                        HihigramPeerBadges.PRESET_HEART,
                        HihigramPeerBadges.PRESET_BOLT,
                        HihigramPeerBadges.PRESET_CHECK,
                        HihigramPeerBadges.PRESET_GEM
                }, HihigramPeerBadges.PRESET_STAR);
        page.text(HihigramFeatureKeys.LOCAL_BADGE_LABEL,
                getString(R.string.HihigramLocalBadgeLabel),
                getString(R.string.HihigramLocalBadgeLabelHint), "");
        page.choice(HihigramFeatureKeys.LOCAL_BADGE_COLOR,
                getString(R.string.HihigramLocalBadgeColor),
                getString(R.string.HihigramLocalBadgeColorAbout),
                new String[]{
                        getString(R.string.HihigramLocalBadgeColorBlue),
                        getString(R.string.HihigramLocalBadgeColorGreen),
                        getString(R.string.HihigramLocalBadgeColorOrange),
                        getString(R.string.HihigramLocalBadgeColorRed),
                        getString(R.string.HihigramLocalBadgeColorPurple),
                        getString(R.string.HihigramLocalBadgeColorPink),
                        getString(R.string.HihigramLocalBadgeColorGold)
                },
                new String[]{
                        HihigramPeerBadges.COLOR_BLUE,
                        HihigramPeerBadges.COLOR_GREEN,
                        HihigramPeerBadges.COLOR_ORANGE,
                        HihigramPeerBadges.COLOR_RED,
                        HihigramPeerBadges.COLOR_PURPLE,
                        HihigramPeerBadges.COLOR_PINK,
                        HihigramPeerBadges.COLOR_GOLD
                }, HihigramPeerBadges.COLOR_BLUE);
        page.toggle(HihigramFeatureKeys.LOCAL_BADGE_ALL_PEERS,
                getString(R.string.HihigramLocalBadgeAllPeers),
                getString(R.string.HihigramLocalBadgeAllPeersAbout), false);
        page.action(getString(R.string.HihigramLocalBadgePreview),
                getString(R.string.HihigramLocalBadgePreviewSummary), a -> showMessage(
                        getString(R.string.HihigramLocalBadgePreview),
                        LocaleController.formatString(R.string.HihigramLocalBadgePreviewValue,
                                HihigramPeerBadges.localLabel(), surfaceLabel(HihigramPeerBadges.localSurface()),
                                colorLabel(HihigramPeerBadges.localColor()))));

        page.header(getString(R.string.HihigramAllBadgesHeader));
        page.toggle(HihigramFeatureKeys.PEER_BADGES_ENABLED,
                getString(R.string.HihigramP2PeerBadgesEnabled),
                getString(R.string.HihigramAllBadgesEnabledAbout), false);
        page.choice(HihigramFeatureKeys.PEER_BADGES_SURFACE,
                getString(R.string.HihigramP2PeerBadgesSurface),
                getString(R.string.HihigramAllBadgesSurfaceAbout),
                surfaceLabels(), SURFACE_VALUES, HihigramPeerBadges.SURFACE_AVATAR);
        for (int i = 0; i < BADGE_BITS.length; i++) {
            final int flag = BADGE_BITS[i];
            boolean enabled = HihigramPeerBadges.isBadgeEnabled(flag);
            page.action(getString(BADGE_LABELS[i]),
                    getString(enabled ? R.string.HihigramOn : R.string.HihigramOff),
                    a -> {
                        HihigramPeerBadges.toggleBadge(flag);
                        a.rebuild();
                    });
        }
        page.info(LocaleController.formatString(R.string.HihigramP2PeerBadgesMaskValue,
                HihigramPeerBadges.mask(), HihigramPeerBadges.describeMask()));
    }
}
