package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramPeerBadges;
import org.telegram.ui.ActionBar.AlertDialog;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-2 PeerBadges: avatar/profile badges with a selectable bitmask and surface. */
public class HihigramPeerBadgesActivity extends HihigramSettingsPageActivity {

    private static final String[] MASK_KEYS = {
            "premium", "verified", "bot", "admin", "founder", "contact", "online"
    };
    private static final int[] MASK_BITS = {
            HihigramPeerBadges.BADGE_PREMIUM,
            HihigramPeerBadges.BADGE_VERIFIED,
            HihigramPeerBadges.BADGE_BOT,
            HihigramPeerBadges.BADGE_ADMIN,
            HihigramPeerBadges.BADGE_FOUNDER,
            HihigramPeerBadges.BADGE_CONTACT,
            HihigramPeerBadges.BADGE_ONLINE
    };

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2PeerBadgesTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramP2PeerBadgesInfo));
        page.toggle(HihigramFeatureKeys.PEER_BADGES_ENABLED,
                LocaleController.getString(R.string.HihigramP2PeerBadgesEnabled),
                LocaleController.getString(R.string.HihigramP2PeerBadgesEnabledAbout), false);
        page.choice(HihigramFeatureKeys.PEER_BADGES_SURFACE,
                LocaleController.getString(R.string.HihigramP2PeerBadgesSurface),
                LocaleController.getString(R.string.HihigramP2PeerBadgesSurfaceAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramP2PeerBadgesSurfaceAvatar),
                        LocaleController.getString(R.string.HihigramP2PeerBadgesSurfaceProfile),
                        LocaleController.getString(R.string.HihigramP2PeerBadgesSurfaceBoth)
                },
                new String[]{
                        HihigramPeerBadges.SURFACE_AVATAR,
                        HihigramPeerBadges.SURFACE_PROFILE,
                        HihigramPeerBadges.SURFACE_BOTH
                }, HihigramPeerBadges.SURFACE_AVATAR);
        page.action(LocaleController.getString(R.string.HihigramP2PeerBadgesMask),
                LocaleController.formatString(R.string.HihigramP2PeerBadgesMaskValue,
                        HihigramPeerBadges.mask(), HihigramPeerBadges.describeMask()),
                R.drawable.msg_permissions, a -> showMaskDialog());
        page.info(LocaleController.getString(R.string.HihigramP2PeerBadgesNote));
    }

    private void showMaskDialog() {
        if (getParentActivity() == null) {
            return;
        }
        final int current = HihigramPeerBadges.mask();
        final android.widget.CheckBox[] boxes = new android.widget.CheckBox[MASK_KEYS.length];
        android.widget.LinearLayout container = new android.widget.LinearLayout(getParentActivity());
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = org.telegram.messenger.AndroidUtilities.dp(20);
        container.setPadding(pad, pad, pad, pad);
        for (int i = 0; i < MASK_KEYS.length; i++) {
            android.widget.CheckBox box = new android.widget.CheckBox(getParentActivity());
            box.setText(LocaleController.getString(maskLabelRes(i)));
            box.setChecked((current & MASK_BITS[i]) != 0);
            container.addView(box);
            boxes[i] = box;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(getString(R.string.HihigramP2PeerBadgesMask))
                .setView(container)
                .setPositiveButton(LocaleController.getString(R.string.Done), (dialog, which) -> {
                    int mask = 0;
                    for (int i = 0; i < boxes.length; i++) {
                        if (boxes[i].isChecked()) {
                            mask |= MASK_BITS[i];
                        }
                    }
                    HihigramPrefs.setString(HihigramFeatureKeys.PEER_BADGES_MASK, String.valueOf(mask));
                    rebuild();
                })
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    private static int maskLabelRes(int index) {
        switch (index) {
            case 0: return R.string.HihigramP2PeerBadgePremium;
            case 1: return R.string.HihigramP2PeerBadgeVerified;
            case 2: return R.string.HihigramP2PeerBadgeBot;
            case 3: return R.string.HihigramP2PeerBadgeAdmin;
            case 4: return R.string.HihigramP2PeerBadgeFounder;
            case 5: return R.string.HihigramP2PeerBadgeContact;
            default: return R.string.HihigramP2PeerBadgeOnline;
        }
    }
}
