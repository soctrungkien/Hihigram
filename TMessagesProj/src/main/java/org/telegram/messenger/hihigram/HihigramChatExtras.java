package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Small, self-contained chat/profile extras ported from popular forks. */
public final class HihigramChatExtras {

    private static final Pattern MENTION_ID_PATTERN =
            Pattern.compile("(?:(?<![A-Za-z0-9_])@|tg://user\\?id=)(\\d{5,15})(?![0-9])");

    private HihigramChatExtras() {
    }

    public static boolean plainTextPasteEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PLAIN_TEXT_PASTE, false);
    }

    public static boolean mentionByIdEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MENTION_BY_ID, false);
    }

    public static boolean hideNewChatFabEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_NEW_CHAT_FAB, false);
    }

    public static boolean copyProfileNameEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.COPY_PROFILE_NAME, false);
    }

    public static boolean defaultHideForwardSender() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.DEFAULT_HIDE_FORWARD_SENDER, false);
    }

    public static final class MentionResult {
        public final String message;
        public final ArrayList<TLRPC.MessageEntity> entities;

        MentionResult(String message, ArrayList<TLRPC.MessageEntity> entities) {
            this.message = message;
            this.entities = entities;
        }
    }

    private static final class MentionToken {
        final int start;
        final int end;
        final long userId;

        MentionToken(int start, int end, long userId) {
            this.start = start;
            this.end = end;
            this.userId = userId;
        }
    }

    /**
     * Replaces {@code @123456} and {@code tg://user?id=123456} with real mention entities.
     * Returns {@code null} when nothing was changed.
     */
    public static MentionResult mentionById(int account, String message, ArrayList<TLRPC.MessageEntity> entities) {
        if (!mentionByIdEnabled() || TextUtils.isEmpty(message) || message.indexOf('@') < 0 && message.indexOf("tg://user?id=") < 0) {
            return null;
        }
        final List<MentionToken> tokens = new ArrayList<>();
        final Matcher matcher = MENTION_ID_PATTERN.matcher(message);
        while (matcher.find()) {
            try {
                long userId = Long.parseLong(matcher.group(1));
                if (userId > 0) {
                    tokens.add(new MentionToken(matcher.start(), matcher.end(), userId));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        if (tokens.isEmpty()) {
            return null;
        }
        final MessagesController controller = MessagesController.getInstance(account);
        final StringBuilder sb = new StringBuilder(message.length());
        final List<int[]> replacements = new ArrayList<>();
        final ArrayList<TLRPC.MessageEntity> newMentions = new ArrayList<>();
        int cursor = 0;
        for (MentionToken token : tokens) {
            TLRPC.User user = controller.getUser(token.userId);
            if (user == null) {
                continue;
            }
            TLRPC.InputUser inputUser = controller.getInputUser(user);
            if (inputUser == null || inputUser instanceof TLRPC.TL_inputUserEmpty) {
                continue;
            }
            String displayName = UserObject.getUserName(user);
            if (TextUtils.isEmpty(displayName)) {
                displayName = "User " + token.userId;
            }
            sb.append(message, cursor, token.start);
            int newOffset = sb.length();
            sb.append(displayName);
            cursor = token.end;
            replacements.add(new int[]{token.start, token.end, displayName.length()});

            TLRPC.TL_inputMessageEntityMentionName mention = new TLRPC.TL_inputMessageEntityMentionName();
            mention.offset = newOffset;
            mention.length = displayName.length();
            mention.user_id = inputUser;
            newMentions.add(mention);
        }
        if (newMentions.isEmpty()) {
            return null;
        }
        final ArrayList<TLRPC.MessageEntity> resultEntities = entities != null ? new ArrayList<>(entities) : new ArrayList<>();
        if (!resultEntities.isEmpty()) {
            int[] offsets = new int[resultEntities.size()];
            int[] lengths = new int[resultEntities.size()];
            for (int i = 0; i < resultEntities.size(); i++) {
                TLRPC.MessageEntity entity = resultEntities.get(i);
                if (entity != null) {
                    offsets[i] = entity.offset;
                    lengths[i] = entity.length;
                }
            }
            remapEntityRanges(offsets, lengths, replacements);
            for (int i = 0; i < resultEntities.size(); i++) {
                TLRPC.MessageEntity entity = resultEntities.get(i);
                if (entity != null) {
                    entity.offset = offsets[i];
                    entity.length = lengths[i];
                }
            }
        }
        sb.append(message, cursor, message.length());
        resultEntities.addAll(newMentions);
        return new MentionResult(sb.toString(), resultEntities);
    }

    private static void remapEntityRanges(int[] offsets, int[] lengths, List<int[]> replacements) {
        int count = Math.min(offsets.length, lengths.length);
        for (int i = 0; i < count; i++) {
            int start = offsets[i];
            int end = start + Math.max(0, lengths[i]);
            int newStart = mapBoundary(start, replacements, false);
            int newEnd = mapBoundary(end, replacements, true);
            offsets[i] = Math.max(0, newStart);
            lengths[i] = Math.max(0, newEnd - offsets[i]);
        }
    }

    private static int mapBoundary(int pos, List<int[]> replacements, boolean isEnd) {
        int shift = 0;
        for (int[] replacement : replacements) {
            int start = replacement[0];
            int end = replacement[1];
            int newLength = replacement[2];
            int delta = newLength - (end - start);
            if (end <= pos) {
                shift += delta;
            } else if (start < pos) {
                return isEnd ? start + shift + newLength : start + shift;
            } else {
                break;
            }
        }
        return pos + shift;
    }
}
