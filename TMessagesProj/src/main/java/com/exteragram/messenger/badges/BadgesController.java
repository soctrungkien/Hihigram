package com.exteragram.messenger.badges;

import com.exteragram.messenger.api.dto.BadgeDTO;

import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import tw.nekomimi.nekogram.helpers.remote.TrustedPluginsRemoteHelper;

import java.util.Collections;
import java.util.Set;

public final class BadgesController {
    public static final BadgesController INSTANCE = new BadgesController();
    private final TrustedPluginsRemoteHelper trustedPluginsRemoteHelper = TrustedPluginsRemoteHelper.getInstance();

    private static final Set<Long> TRUSTED_PLUGINS_DEFAULT = Collections.singleton(4422962060L);

    /* Badge document ids kept from upstream exteraGram for compatibility. */
    public static final BadgeDTO DEV_BADGE = new BadgeDTO(5359407509327085568L, null);
    public static final BadgeDTO SUPPORTER_BADGE = new BadgeDTO(5391059537102927631L, null);
    public static final BadgeDTO TRUSTED_BADGE = new BadgeDTO(5452008215409629764L, null);

    private BadgesController() {
    }

    public void init() {
        trustedPluginsRemoteHelper.preload();
    }

    /**
     * Static form used by the ported plugin catalog. The badge service itself
     * is not ported, so this always returns {@code null}.
     */
    public static BadgeDTO getBadge(TLObject obj) {
        return null;
    }

    public BadgeDTO getBadge() {
        return getBadge(UserConfig.getInstance(UserConfig.selectedAccount).getCurrentUser());
    }

    public static boolean isTrusted(long dialogId) {
        return INSTANCE.trustedPluginsRemoteHelper.isTrusted(dialogId, TRUSTED_PLUGINS_DEFAULT);
    }

    /** Stub: supporter state is not tracked in this port. */
    public boolean isSupporter(long id) {
        return false;
    }

    /** Stub: supporter numbers are not tracked in this port. */
    public Integer getNumber(long id) {
        return null;
    }

    public static Integer getNumber(TLObject peer) {
        return null;
    }

    public static String formatNumber(int number) {
        return "#" + number;
    }

    /** Stub: developer state is not tracked in this port. */
    public boolean isDeveloper() {
        return false;
    }

    public boolean isDeveloper(long id) {
        return false;
    }

    /** Stub: badge ownership is not tracked in this port. */
    public boolean hasBadge() {
        return false;
    }

    public boolean hasBadge(TLObject obj) {
        return false;
    }

    /** Stub: badge changes are not supported in this port. */
    public boolean canChangeBadge(long id) {
        return false;
    }

    public boolean canChangeBadge(TLRPC.User user) {
        return false;
    }

    public BadgeDTO getDefaultBadge(TLObject peer) {
        return null;
    }

    public long getCustomBadgeId(TLObject peer) {
        return 0L;
    }

    public boolean shouldUseSecondaryBadgeSlot(TLRPC.User user, BadgeDTO badge) {
        return false;
    }

    public BadgeDTO getSecondaryBadge(TLRPC.User user) {
        return null;
    }
}
