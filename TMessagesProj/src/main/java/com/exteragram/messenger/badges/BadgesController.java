package com.exteragram.messenger.badges;

import com.exteragram.messenger.api.dto.BadgeDTO;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import tw.nekomimi.nekogram.helpers.remote.TrustedPluginsRemoteHelper;

import java.util.Objects;

public final class BadgesController {
    public static final BadgesController INSTANCE = new BadgesController();
    private final TrustedPluginsRemoteHelper trustedPluginsRemoteHelper = TrustedPluginsRemoteHelper.getInstance();

    private final ExteraProfileBadgeSource profileBadges = new ExteraProfileBadgeSource();

    /* Badge document ids kept from upstream exteraGram for compatibility. */
    public static final BadgeDTO DEV_BADGE = new BadgeDTO(5359407509327085568L, null);
    public static final BadgeDTO SUPPORTER_BADGE = new BadgeDTO(5391059537102927631L, null);
    public static final BadgeDTO TRUSTED_BADGE = new BadgeDTO(5452008215409629764L, null);

    private BadgesController() {
    }

    public void init() {
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (UserConfig.getInstance(account).isClientActivated()) {
                trustedPluginsRemoteHelper.preload(account);
                profile(UserConfig.getInstance(account).getCurrentUser());
            }
        }
    }

    /** Existing entry point; profile integrations should pass their own account below. */
    public static BadgeDTO getBadge(TLObject obj) {
        return getBadge(obj, UserConfig.selectedAccount);
    }

    public static BadgeDTO getBadge(TLObject obj, int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT
                || !UserConfig.getInstance(account).isClientActivated()
                || !ApiBadgeController.INSTANCE.isEnabled()) {
            return null;
        }
        if (obj instanceof TLRPC.Chat && INSTANCE.recognizedPluginSource(((TLRPC.Chat) obj).id, account) != null) {
            return TRUSTED_BADGE;
        }
        ExteraProfileBadgeSource.Profile profile = INSTANCE.profile(obj);
        return profile != null ? profile.badge : null;
    }

    public static String getBadgeContentDescription(BadgeDTO badge) {
        return LocaleController.getString(badge == TRUSTED_BADGE
                ? R.string.HihigramPluginPublisherBadge : R.string.HihigramExteraBadge);
    }

    /** Publisher identity/listing only. It never authenticates or approves plugin bytes. */
    public String recognizedPluginSource(long channelId, int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT
                || !UserConfig.getInstance(account).isClientActivated()) return null;
        return trustedPluginsRemoteHelper.recognition(channelId, account);
    }

    private ExteraProfileBadgeSource.Profile profile(TLObject obj) {
        if (obj instanceof TLRPC.User) {
            return profileBadges.get(((TLRPC.User) obj).id, true);
        }
        if (obj instanceof TLRPC.Chat) {
            return profileBadges.get(((TLRPC.Chat) obj).id, false);
        }
        return null;
    }

    public BadgeDTO getBadge() {
        return getBadge(UserConfig.getInstance(UserConfig.selectedAccount).getCurrentUser());
    }

    public static boolean isTrusted(long dialogId) {
        return INSTANCE.recognizedPluginSource(dialogId, UserConfig.selectedAccount) != null;
    }

    public boolean isSupporter(long id) {
        return isSupporter(profileBadges.get(id, true));
    }

    private static boolean isSupporter(ExteraProfileBadgeSource.Profile profile) {
        return profile != null && ("SUPPORTER".equals(profile.status) || "DEVELOPER".equals(profile.status));
    }

    public Integer getNumber(long id) {
        ExteraProfileBadgeSource.Profile profile = profileBadges.get(id, true);
        return isSupporter(profile) ? profile.number : null;
    }

    public static Integer getNumber(TLObject peer) {
        ExteraProfileBadgeSource.Profile profile = INSTANCE.profile(peer);
        return isSupporter(profile) ? profile.number : null;
    }

    public static String formatNumber(int number) {
        return "#" + number;
    }

    public boolean isDeveloper() {
        return isDeveloper(UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId());
    }

    public boolean isDeveloper(long id) {
        ExteraProfileBadgeSource.Profile profile = profileBadges.get(id, true);
        return profile != null && "DEVELOPER".equals(profile.status);
    }

    public boolean hasBadge() {
        return getBadge() != null;
    }

    public boolean hasBadge(TLObject obj) {
        return getBadge(obj) != null;
    }

    /** Read-only ownership from upstream. Badge editing/bot requests are not implemented here. */
    public boolean canChangeBadge(long id) {
        ExteraProfileBadgeSource.Profile profile = profileBadges.get(id, true);
        return profile != null && profile.canChange;
    }

    public boolean canChangeBadge(TLRPC.User user) {
        return user != null && canChangeBadge(user.id);
    }

    public BadgeDTO getDefaultBadge(TLObject peer) {
        if (!(peer instanceof TLRPC.User) && !(peer instanceof TLRPC.Chat)
                || !ApiBadgeController.INSTANCE.isEnabled()) return null;
        return defaultBadge(profile(peer));
    }

    private static BadgeDTO defaultBadge(ExteraProfileBadgeSource.Profile profile) {
        // Upstream comparison baseline, not a status grant or a synthesized display badge.
        // getBadge still returns only the API badge (or recognized publisher provenance).
        return profile != null && "DEVELOPER".equals(profile.status) ? DEV_BADGE : SUPPORTER_BADGE;
    }

    public long getCustomBadgeId(TLObject peer) {
        return getCustomBadgeId(peer, UserConfig.selectedAccount);
    }

    public long getCustomBadgeId(TLObject peer, int account) {
        BadgeDTO badge = getBadge(peer, account);
        if (badge == null) return 0L;
        BadgeDTO defaultBadge = getDefaultBadge(peer);
        return defaultBadge != null && badge.documentId != defaultBadge.documentId ? badge.documentId : 0L;
    }

    public boolean shouldUseSecondaryBadgeSlot(TLRPC.User user, BadgeDTO badge) {
        if (badge == null || user == null || !ApiBadgeController.INSTANCE.isEnabled()) return false;
        ExteraProfileBadgeSource.Profile profile = profile(user);
        if (profile == null || !profile.canChange || !sameBadge(badge, profile.badge)) {
            return false;
        }
        // Upstream: change eligibility AND (custom badge OR developer). Do not infer
        // supporter status or editing ownership from an arbitrary supplied document ID.
        return "DEVELOPER".equals(profile.status) || !sameBadge(badge, defaultBadge(profile));
    }

    private static boolean sameBadge(BadgeDTO first, BadgeDTO second) {
        return first != null && second != null && first.documentId == second.documentId && Objects.equals(first.text, second.text);
    }

    public BadgeDTO getSecondaryBadge(TLRPC.User user) {
        return getSecondaryBadge(user, UserConfig.selectedAccount);
    }

    public BadgeDTO getSecondaryBadge(TLRPC.User user, int account) {
        BadgeDTO badge = getBadge(user, account);
        return shouldUseSecondaryBadgeSlot(user, badge) ? badge : null;
    }
}
