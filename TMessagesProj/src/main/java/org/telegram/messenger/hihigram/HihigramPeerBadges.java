package org.telegram.messenger.hihigram;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.TextUtils;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-2 PeerBadges: draws compact badges on avatars (and optionally profile
 * headers) driven by a bitmask. Avatar drawing is best-effort and never throws
 * into the UI thread.
 */
public final class HihigramPeerBadges {
    public static final int BADGE_PREMIUM = 1;
    public static final int BADGE_VERIFIED = 1 << 1;
    public static final int BADGE_BOT = 1 << 2;
    public static final int BADGE_ADMIN = 1 << 3;
    public static final int BADGE_FOUNDER = 1 << 4;
    public static final int BADGE_CONTACT = 1 << 5;
    public static final int BADGE_ONLINE = 1 << 6;
    public static final int BADGE_DEFAULT = BADGE_PREMIUM | BADGE_VERIFIED | BADGE_BOT | BADGE_ADMIN | BADGE_CONTACT;

    public static final String SURFACE_AVATAR = "avatar";
    public static final String SURFACE_PROFILE = "profile";
    public static final String SURFACE_BOTH = "both";

    private HihigramPeerBadges() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PEER_BADGES_ENABLED, false);
    }

    public static int mask() {
        try {
            return Integer.parseInt(HihigramPrefs.getString(HihigramFeatureKeys.PEER_BADGES_MASK,
                    String.valueOf(BADGE_DEFAULT)).trim());
        } catch (Exception e) {
            return BADGE_DEFAULT;
        }
    }

    public static String surface() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.PEER_BADGES_SURFACE, SURFACE_AVATAR);
        if (SURFACE_PROFILE.equals(value) || SURFACE_BOTH.equals(value)) {
            return value;
        }
        return SURFACE_AVATAR;
    }

    public static boolean showOnAvatar() {
        if (!isEnabled()) {
            return false;
        }
        String surface = surface();
        return SURFACE_AVATAR.equals(surface) || SURFACE_BOTH.equals(surface);
    }

    public static boolean showOnProfile() {
        if (!isEnabled()) {
            return false;
        }
        String surface = surface();
        return SURFACE_PROFILE.equals(surface) || SURFACE_BOTH.equals(surface);
    }

    public static int badgesForUser(TLRPC.User user) {
        if (user == null) {
            return 0;
        }
        int result = 0;
        int mask = mask();
        if ((mask & BADGE_PREMIUM) != 0 && user.premium) {
            result |= BADGE_PREMIUM;
        }
        if ((mask & BADGE_VERIFIED) != 0 && user.verified) {
            result |= BADGE_VERIFIED;
        }
        if ((mask & BADGE_BOT) != 0 && user.bot) {
            result |= BADGE_BOT;
        }
        if ((mask & BADGE_CONTACT) != 0 && user.contact) {
            result |= BADGE_CONTACT;
        }
        if ((mask & BADGE_ONLINE) != 0 && user.status != null && user.status.expires > 0) {
            result |= BADGE_ONLINE;
        }
        return result;
    }

    public static int badgesForPeer(long peerId) {
        if (peerId == 0) {
            return 0;
        }
        try {
            MessagesController controller = MessagesController.getInstance(UserConfig.selectedAccount);
            if (peerId > 0) {
                return badgesForUser(controller.getUser(peerId));
            }
            TLRPC.Chat chat = controller.getChat(-peerId);
            if (chat == null) {
                return 0;
            }
            int mask = mask();
            int result = 0;
            if ((mask & BADGE_VERIFIED) != 0 && chat.verified) {
                result |= BADGE_VERIFIED;
            }
            if ((mask & BADGE_FOUNDER) != 0 && chat.creator) {
                result |= BADGE_FOUNDER;
            }
            if ((mask & BADGE_ADMIN) != 0 && (chat.admin_rights != null || chat.creator)) {
                result |= BADGE_ADMIN;
            }
            return result;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static final Paint BADGE_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint TEXT_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Called at the end of AvatarDrawable.draw for normal peer avatars. */
    public static void drawAvatarBadges(Canvas canvas, Rect bounds, long peerId) {
        if (!showOnAvatar() || canvas == null || bounds == null || bounds.width() <= 0) {
            return;
        }
        int badges = badgesForPeer(peerId);
        if (badges == 0) {
            return;
        }
        try {
            float size = Math.max(1f, bounds.width() * 0.22f);
            float left = bounds.left + bounds.width() - size * 0.92f;
            float top = bounds.top + bounds.height() - size * 0.92f;
            float radius = size / 2f;
            BADGE_PAINT.setColor(badgeColor(badges));
            BADGE_PAINT.setAlpha(235);
            canvas.drawCircle(left + radius, top + radius, radius, BADGE_PAINT);
            TEXT_PAINT.setColor(Color.WHITE);
            TEXT_PAINT.setTextAlign(Paint.Align.CENTER);
            TEXT_PAINT.setTextSize(size * 0.62f);
            TEXT_PAINT.setFakeBoldText(true);
            String glyph = badgeGlyph(badges);
            Paint.FontMetrics fm = TEXT_PAINT.getFontMetrics();
            float baseline = top + radius - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(glyph, left + radius, baseline, TEXT_PAINT);
        } catch (Throwable ignored) {
        }
    }

    private static int badgeColor(int badges) {
        if ((badges & BADGE_PREMIUM) != 0) {
            return 0xFF9C6ADE;
        }
        if ((badges & BADGE_VERIFIED) != 0) {
            return 0xFF2E8BFF;
        }
        if ((badges & BADGE_BOT) != 0) {
            return 0xFF00897B;
        }
        if ((badges & (BADGE_FOUNDER | BADGE_ADMIN)) != 0) {
            return 0xFFE07B00;
        }
        if ((badges & BADGE_ONLINE) != 0) {
            return 0xFF34A853;
        }
        return 0xFF6B7280;
    }

    private static String badgeGlyph(int badges) {
        if ((badges & BADGE_PREMIUM) != 0) {
            return "P";
        }
        if ((badges & BADGE_VERIFIED) != 0) {
            return "V";
        }
        if ((badges & BADGE_BOT) != 0) {
            return "B";
        }
        if ((badges & BADGE_FOUNDER) != 0) {
            return "F";
        }
        if ((badges & BADGE_ADMIN) != 0) {
            return "A";
        }
        if ((badges & BADGE_ONLINE) != 0) {
            return "O";
        }
        return "C";
    }

    /** Short textual summary for the settings page. */
    public static String describeMask() {
        int mask = mask();
        StringBuilder builder = new StringBuilder();
        append(builder, mask, BADGE_PREMIUM, "Premium");
        append(builder, mask, BADGE_VERIFIED, "Verified");
        append(builder, mask, BADGE_BOT, "Bot");
        append(builder, mask, BADGE_ADMIN, "Admin");
        append(builder, mask, BADGE_FOUNDER, "Founder");
        append(builder, mask, BADGE_CONTACT, "Contact");
        append(builder, mask, BADGE_ONLINE, "Online");
        return builder.length() == 0 ? "none" : builder.toString();
    }

    private static void append(StringBuilder builder, int mask, int flag, String label) {
        if ((mask & flag) == 0) {
            return;
        }
        if (builder.length() > 0) {
            builder.append(", ");
        }
        builder.append(label);
    }
}
