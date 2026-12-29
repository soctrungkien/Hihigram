package org.telegram.messenger.hihigram;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Peer badges with two independent layers:
 *  - "Local badge": a custom, client-only badge (glyph or label + color) for
 *    your own profile or optionally every peer.
 *  - "All badges": the built-in status badges (premium, verified, bot, admin,
 *    founder, contact, online), each individually toggleable.
 * Both can target avatars, profile headers or both.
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

    public static final String PRESET_STAR = "star";
    public static final String PRESET_CROWN = "crown";
    public static final String PRESET_HEART = "heart";
    public static final String PRESET_BOLT = "bolt";
    public static final String PRESET_CHECK = "check";
    public static final String PRESET_GEM = "gem";

    public static final String COLOR_BLUE = "#3390EC";
    public static final String COLOR_GREEN = "#2EAD5B";
    public static final String COLOR_ORANGE = "#F28C28";
    public static final String COLOR_RED = "#E5484D";
    public static final String COLOR_PURPLE = "#8B5CF6";
    public static final String COLOR_PINK = "#EC4899";
    public static final String COLOR_GOLD = "#D4A017";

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

    public static boolean isBadgeEnabled(int flag) {
        return (mask() & flag) != 0;
    }

    public static void toggleBadge(int flag) {
        HihigramPrefs.setString(HihigramFeatureKeys.PEER_BADGES_MASK, String.valueOf(mask() ^ flag));
    }

    public static String normalizeSurface(String value, String fallback) {
        if (SURFACE_PROFILE.equals(value) || SURFACE_BOTH.equals(value) || SURFACE_AVATAR.equals(value)) {
            return value;
        }
        return fallback;
    }

    public static String surface() {
        return normalizeSurface(HihigramPrefs.getString(HihigramFeatureKeys.PEER_BADGES_SURFACE, SURFACE_AVATAR), SURFACE_AVATAR);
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

    public static boolean localEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_BADGE_ENABLED, false);
    }

    public static String localSurface() {
        return normalizeSurface(HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_BADGE_SURFACE, SURFACE_BOTH), SURFACE_BOTH);
    }

    public static boolean localOnAvatar() {
        if (!localEnabled()) {
            return false;
        }
        String s = localSurface();
        return SURFACE_AVATAR.equals(s) || SURFACE_BOTH.equals(s);
    }

    public static boolean localOnProfile() {
        if (!localEnabled()) {
            return false;
        }
        String s = localSurface();
        return SURFACE_PROFILE.equals(s) || SURFACE_BOTH.equals(s);
    }

    public static boolean localAllPeers() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.LOCAL_BADGE_ALL_PEERS, false);
    }

    public static String localPreset() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_BADGE_PRESET, PRESET_STAR);
        if (PRESET_CROWN.equals(value) || PRESET_HEART.equals(value) || PRESET_BOLT.equals(value)
                || PRESET_CHECK.equals(value) || PRESET_GEM.equals(value) || PRESET_STAR.equals(value)) {
            return value;
        }
        return PRESET_STAR;
    }

    public static String localColor() {
        return HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_BADGE_COLOR, COLOR_BLUE);
    }

    public static int localColorInt() {
        return parseColor(localColor(), 0xFF3390EC);
    }

    public static String localLabel() {
        String custom = HihigramPrefs.getString(HihigramFeatureKeys.LOCAL_BADGE_LABEL, "");
        if (custom != null) {
            custom = custom.trim();
            if (!custom.isEmpty()) {
                // keep badges compact; allow up to 12 code points
                if (custom.length() > 12) {
                    custom = custom.substring(0, 12);
                }
                return custom;
            }
        }
        String preset = localPreset();
        if (PRESET_CROWN.equals(preset)) {
            return "\u265B";
        }
        if (PRESET_HEART.equals(preset)) {
            return "\u2665";
        }
        if (PRESET_BOLT.equals(preset)) {
            return "\u26A1";
        }
        if (PRESET_CHECK.equals(preset)) {
            return "\u2714";
        }
        if (PRESET_GEM.equals(preset)) {
            return "\u25C6";
        }
        return "\u2605";
    }

    private static boolean shouldDrawLocal(boolean isSelf) {
        return localAllPeers() || isSelf;
    }

    private static boolean isSelfUser(long peerId) {
        if (peerId <= 0) {
            return false;
        }
        try {
            return UserConfig.getInstance(UserConfig.selectedAccount).getClientUserId() == peerId;
        } catch (Throwable ignored) {
            return false;
        }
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

    public static int badgesForChat(TLRPC.Chat chat) {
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
            return badgesForChat(controller.getChat(-peerId));
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static final Paint BADGE_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint TEXT_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint PILL_TEXT_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF TEMP_RECT = new RectF();

    /** Called at the end of AvatarDrawable.draw for normal peer avatars. */
    public static void drawAvatarBadges(Canvas canvas, Rect bounds, long peerId) {
        if (canvas == null || bounds == null || bounds.width() <= 0) {
            return;
        }
        try {
            boolean isSelf = isSelfUser(peerId);
            if (localOnAvatar() && shouldDrawLocal(isSelf)) {
                drawLocalPill(canvas, bounds, localLabel(), localColorInt());
            }
            if (!showOnAvatar()) {
                return;
            }
            int badges = badgesForPeer(peerId);
            if (badges == 0) {
                return;
            }
            float size = Math.max(1f, bounds.width() * 0.22f);
            float left = bounds.left + bounds.width() - size * 0.92f;
            float top = bounds.top + bounds.height() - size * 0.92f;
            drawSystemCircle(canvas, left + size / 2f, top + size / 2f, size, badges);
        } catch (Throwable ignored) {
        }
    }

    private static void drawSystemCircle(Canvas canvas, float cx, float cy, float size, int badges) {
        float radius = size / 2f;
        BADGE_PAINT.setColor(badgeColor(badges));
        BADGE_PAINT.setAlpha(235);
        BADGE_PAINT.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, radius, BADGE_PAINT);
        // subtle ring for contrast
        BADGE_PAINT.setStyle(Paint.Style.STROKE);
        BADGE_PAINT.setStrokeWidth(Math.max(1f, size * 0.06f));
        BADGE_PAINT.setColor(0x66FFFFFF);
        canvas.drawCircle(cx, cy, radius - size * 0.03f, BADGE_PAINT);
        BADGE_PAINT.setStyle(Paint.Style.FILL);
        TEXT_PAINT.setColor(Color.WHITE);
        TEXT_PAINT.setTextAlign(Paint.Align.CENTER);
        TEXT_PAINT.setTextSize(size * 0.58f);
        TEXT_PAINT.setTypeface(AndroidUtilities.bold());
        Paint.FontMetrics fm = TEXT_PAINT.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(badgeGlyph(badges), cx, baseline, TEXT_PAINT);
    }

    private static void drawLocalPill(Canvas canvas, Rect bounds, String label, int color) {
        if (TextUtils.isEmpty(label)) {
            return;
        }
        float h = Math.max(1f, bounds.width() * 0.235f);
        PILL_TEXT_PAINT.setTypeface(AndroidUtilities.bold());
        PILL_TEXT_PAINT.setTextAlign(Paint.Align.CENTER);
        PILL_TEXT_PAINT.setColor(Color.WHITE);
        float textSize = h * 0.60f;
        PILL_TEXT_PAINT.setTextSize(textSize);
        float textWidth = PILL_TEXT_PAINT.measureText(label);
        float maxTextWidth = bounds.width() * 0.58f;
        if (textWidth > maxTextWidth && textWidth > 0f) {
            textSize *= Math.max(0.5f, maxTextWidth / textWidth);
            PILL_TEXT_PAINT.setTextSize(textSize);
            textWidth = PILL_TEXT_PAINT.measureText(label);
        }
        float padX = h * 0.32f;
        float w = textWidth + padX * 2f;
        float left = bounds.left + bounds.width() * 0.03f;
        float top = bounds.top + bounds.width() * 0.03f;
        TEMP_RECT.set(left, top, left + w, top + h);
        BADGE_PAINT.setColor(color);
        BADGE_PAINT.setAlpha(245);
        BADGE_PAINT.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(TEMP_RECT, h / 2f, h / 2f, BADGE_PAINT);
        BADGE_PAINT.setStyle(Paint.Style.STROKE);
        BADGE_PAINT.setStrokeWidth(Math.max(1f, h * 0.06f));
        BADGE_PAINT.setColor(0x59FFFFFF);
        canvas.drawRoundRect(TEMP_RECT, h / 2f, h / 2f, BADGE_PAINT);
        BADGE_PAINT.setStyle(Paint.Style.FILL);
        Paint.FontMetrics fm = PILL_TEXT_PAINT.getFontMetrics();
        float baseline = top + h / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, left + w / 2f, baseline, PILL_TEXT_PAINT);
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

    /** Short localized summary for the settings page. */
    public static String describeMask() {
        int mask = mask();
        StringBuilder builder = new StringBuilder();
        append(builder, mask, BADGE_PREMIUM, LocaleController.getString(R.string.HihigramP2PeerBadgePremium));
        append(builder, mask, BADGE_VERIFIED, LocaleController.getString(R.string.HihigramP2PeerBadgeVerified));
        append(builder, mask, BADGE_BOT, LocaleController.getString(R.string.HihigramP2PeerBadgeBot));
        append(builder, mask, BADGE_ADMIN, LocaleController.getString(R.string.HihigramP2PeerBadgeAdmin));
        append(builder, mask, BADGE_FOUNDER, LocaleController.getString(R.string.HihigramP2PeerBadgeFounder));
        append(builder, mask, BADGE_CONTACT, LocaleController.getString(R.string.HihigramP2PeerBadgeContact));
        append(builder, mask, BADGE_ONLINE, LocaleController.getString(R.string.HihigramP2PeerBadgeOnline));
        return builder.length() == 0 ? LocaleController.getString(R.string.HihigramPeerBadgeNone) : builder.toString();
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

    private static int parseColor(String raw, int fallback) {
        if (raw == null) {
            return fallback;
        }
        try {
            String value = raw.trim();
            if (!value.startsWith("#")) {
                value = "#" + value;
            }
            if (value.length() == 7) {
                return Color.parseColor(value);
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    /** Drawable used next to the profile name (also combines local + system badges). */
    public static Drawable createProfileBadge(TLRPC.User user, TLRPC.Chat chat) {
        int badges = 0;
        boolean isSelf = false;
        if (user != null) {
            isSelf = user.self || isSelfUser(user.id);
            if (showOnProfile()) {
                badges = badgesForUser(user);
            }
        } else if (chat != null) {
            if (showOnProfile()) {
                badges = badgesForChat(chat);
            }
        } else {
            return null;
        }
        boolean local = localOnProfile() && shouldDrawLocal(isSelf);
        if (badges == 0 && !local) {
            return null;
        }
        return new ProfileBadgeDrawable(badges, local ? localLabel() : null, local ? localColorInt() : 0);
    }

    public static final class ProfileBadgeDrawable extends Drawable {
        private final int badges;
        private final String localLabel;
        private final int localColor;
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private int alpha = 255;

        ProfileBadgeDrawable(int badges, String localLabel, int localColor) {
            this.badges = badges;
            this.localLabel = localLabel;
            this.localColor = localColor;
        }

        @Override
        public int getIntrinsicWidth() {
            float density = AndroidUtilities.density;
            float width = 0f;
            if (!TextUtils.isEmpty(localLabel)) {
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextSize(AndroidUtilities.dp(11));
                float text = textPaint.measureText(localLabel);
                width += text + AndroidUtilities.dp(12);
            }
            if (badges != 0) {
                if (width > 0f) {
                    width += AndroidUtilities.dp(3);
                }
                width += AndroidUtilities.dp(18);
            }
            return Math.max(1, Math.round(width));
        }

        @Override
        public int getIntrinsicHeight() {
            return AndroidUtilities.dp(20);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b == null || b.width() <= 0) {
                return;
            }
            float h = Math.min(b.height(), AndroidUtilities.dp(20));
            float cy = b.exactCenterY();
            float x = b.left;
            int baseAlpha = alpha;
            if (!TextUtils.isEmpty(localLabel)) {
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setTextSize(AndroidUtilities.dp(11));
                textPaint.setColor(Color.WHITE);
                textPaint.setAlpha(baseAlpha);
                float maxText = Math.max(0f, b.width() - (badges != 0 ? AndroidUtilities.dp(21) : 0) - AndroidUtilities.dp(12));
                float textWidth = textPaint.measureText(localLabel);
                float size = 11f;
                if (textWidth > maxText && textWidth > 0f) {
                    size *= Math.max(0.55f, maxText / textWidth);
                    textPaint.setTextSize(AndroidUtilities.dp(size));
                    textWidth = textPaint.measureText(localLabel);
                }
                float w = Math.min(b.width() - (badges != 0 ? AndroidUtilities.dp(21) : 0), textWidth + AndroidUtilities.dp(12));
                rect.set(x, cy - h / 2f, x + w, cy + h / 2f);
                bgPaint.setStyle(Paint.Style.FILL);
                bgPaint.setColor(localColor);
                bgPaint.setAlpha(baseAlpha);
                canvas.drawRoundRect(rect, h / 2f, h / 2f, bgPaint);
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                canvas.drawText(localLabel, x + w / 2f, cy - (fm.ascent + fm.descent) / 2f, textPaint);
                x += w + AndroidUtilities.dp(3);
            }
            if (badges != 0) {
                float size = Math.min(h, AndroidUtilities.dp(18));
                float cx = x + size / 2f;
                int savedAlpha = BADGE_PAINT.getAlpha();
                BADGE_PAINT.setAlpha(baseAlpha);
                drawSystemCircle(canvas, cx, cy, size, badges);
                BADGE_PAINT.setAlpha(savedAlpha);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            this.alpha = alpha;
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSPARENT;
        }
    }

    /** Combines an existing profile badge (API/Extera) with the Hihigram badge. */
    public static final class ProfileBadgePair extends Drawable {
        private final Drawable first;
        private final Drawable second;

        public ProfileBadgePair(Drawable first, Drawable second) {
            this.first = first;
            this.second = second;
        }

        @Override
        public int getIntrinsicWidth() {
            int fw = first == null ? 0 : first.getIntrinsicWidth();
            int sw = second == null ? 0 : second.getIntrinsicWidth();
            return fw + (fw > 0 && sw > 0 ? AndroidUtilities.dp(2) : 0) + sw;
        }

        @Override
        public int getIntrinsicHeight() {
            int fh = first == null ? 0 : first.getIntrinsicHeight();
            int sh = second == null ? 0 : second.getIntrinsicHeight();
            return Math.max(fh, sh);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b == null) {
                return;
            }
            syncChildCallback();
            int x = b.left;
            if (first != null) {
                int fw = first.getIntrinsicWidth();
                int fh = first.getIntrinsicHeight();
                first.setBounds(x, b.top + (b.height() - fh) / 2, x + fw, b.top + (b.height() + fh) / 2);
                first.draw(canvas);
                x += fw + AndroidUtilities.dp(2);
            }
            if (second != null) {
                int sw = second.getIntrinsicWidth();
                int sh = second.getIntrinsicHeight();
                second.setBounds(x, b.top + (b.height() - sh) / 2, x + sw, b.top + (b.height() + sh) / 2);
                second.draw(canvas);
            }
        }

        @Override
        public void setBounds(int left, int top, int right, int bottom) {
            super.setBounds(left, top, right, bottom);
        }

        private void syncChildCallback() {
            Callback cb = getCallback();
            if (first != null && first.getCallback() != cb) {
                first.setCallback(cb);
            }
            if (second != null && second.getCallback() != cb) {
                second.setCallback(cb);
            }
        }

        @Override
        public boolean setVisible(boolean visible, boolean restart) {
            boolean changed = super.setVisible(visible, restart);
            syncChildCallback();
            if (first != null) {
                first.setVisible(visible, restart);
            }
            if (second != null) {
                second.setVisible(visible, restart);
            }
            return changed;
        }

        @Override
        public void setAlpha(int alpha) {
            if (first != null) {
                first.setAlpha(alpha);
            }
            if (second != null) {
                second.setAlpha(alpha);
            }
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            if (first != null) {
                first.setColorFilter(colorFilter);
            }
            if (second != null) {
                second.setColorFilter(colorFilter);
            }
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSPARENT;
        }
    }
}
