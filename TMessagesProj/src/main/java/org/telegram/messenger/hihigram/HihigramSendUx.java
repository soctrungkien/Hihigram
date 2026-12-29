package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Text transformations and display helpers for P0-6. */
public final class HihigramSendUx {
    private static final Pattern MENTION = Pattern.compile("(@[A-Za-z0-9_]{3,})(?!,)");

    private HihigramSendUx() {
    }

    public static boolean confirmSticker() { return HihigramPrefs.getBool(HihigramFeatureKeys.CONFIRM_STICKER, false); }
    public static boolean confirmGif() { return HihigramPrefs.getBool(HihigramFeatureKeys.CONFIRM_GIF, false); }
    public static boolean confirmVideo() { return HihigramPrefs.getBool(HihigramFeatureKeys.CONFIRM_VIDEO, false); }
    public static boolean confirmVoice() { return HihigramPrefs.getBool(HihigramFeatureKeys.CONFIRM_VOICE, false); }

    public static boolean autoInsertGifCaption() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AUTO_INSERT_GIF_CAPTION, false);
    }

    public static String defaultGifCaption() {
        return "GIF";
    }

    public static boolean autoReplaceRepeat() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AUTO_REPLACE_REPEAT, false);
    }

    public static int repeatThreshold() {
        int value = HihigramPrefs.getInt(HihigramFeatureKeys.AUTO_REPLACE_REPEAT_THRESHOLD, 3);
        return Math.max(2, Math.min(20, value));
    }

    public static boolean autoSplitEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AUTO_SPLIT_ENABLED, false);
    }

    public static int autoSplitLength() {
        int value = HihigramPrefs.getInt(HihigramFeatureKeys.AUTO_SPLIT_LENGTH, 4096);
        return Math.max(100, Math.min(4096, value));
    }

    public static boolean addCommaAfterMention() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.ADD_COMMA_AFTER_MENTION, false);
    }

    public static boolean showVoteCount() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SHOW_VOTE_COUNT, false);
    }

    public static boolean showPollResults() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SHOW_POLL_RESULTS, false);
    }

    public static boolean showRecentOnline() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SHOW_RECENT_ONLINE, false);
    }

    public static boolean showServicesTime() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SHOW_SERVICES_TIME, false);
    }

    public static boolean showMediaFileSize() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SHOW_MEDIA_FILE_SIZE, false);
    }

    public static boolean autoQuoteReplies() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AUTO_QUOTE_REPLIES, false);
    }

    public static boolean keepFormattingOnSend() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.KEEP_FORMATTING_ON_SEND, false);
    }

    public static String transformOutgoingText(CharSequence input) {
        if (input == null) {
            return null;
        }
        String text = input.toString();
        boolean changed = false;
        if (addCommaAfterMention()) {
            Matcher matcher = MENTION.matcher(text);
            StringBuffer buffer = new StringBuffer();
            while (matcher.find()) {
                String token = matcher.group(1);
                int end = matcher.end();
                if (end < text.length() && (text.charAt(end) == ' ' || text.charAt(end) == '\n')) {
                    matcher.appendReplacement(buffer, Matcher.quoteReplacement(token + ","));
                    changed = true;
                }
            }
            if (changed) {
                matcher.appendTail(buffer);
                text = buffer.toString();
            }
        }
        if (autoReplaceRepeat()) {
            String collapsed = collapseRepeats(text, repeatThreshold(), changed);
            if (!collapsed.equals(text)) {
                text = collapsed;
                changed = true;
            }
        }
        return changed ? text : input.toString();
    }

    private static String collapseRepeats(String text, int threshold, boolean mentionsChanged) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        StringBuilder result = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (Character.isLetterOrDigit(c) || Character.isWhitespace(c)) {
                result.append(c);
                i++;
                continue;
            }
            int run = 1;
            while (i + run < text.length() && text.charAt(i + run) == c) {
                run++;
            }
            int keep = Math.min(run, threshold);
            for (int j = 0; j < keep; j++) {
                result.append(c);
            }
            i += run;
        }
        return result.toString();
    }

    public static List<String> splitText(String text, int maxLen) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        int limit = Math.max(80, maxLen);
        String remaining = text;
        while (remaining.length() > limit) {
            int cut = -1;
            for (int i = limit; i > limit / 2; i--) {
                char c = remaining.charAt(i);
                if (c == '\n' || c == ' ' || c == '.' || c == ',' || c == ';') {
                    cut = i + 1;
                    break;
                }
            }
            if (cut <= 0) {
                cut = limit;
            }
            String chunk = remaining.substring(0, cut).trim();
            if (!chunk.isEmpty()) {
                result.add(chunk);
            }
            remaining = remaining.substring(cut);
        }
        if (!remaining.trim().isEmpty()) {
            result.add(remaining.trim());
        }
        return result;
    }

    public static String formatFileSize(long bytes) {
        if (bytes < 0) {
            return "";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format(Locale.US, "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format(Locale.US, "%.1f MB", mb);
        }
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    public static String formatPollCount(int count) {
        return String.valueOf(count);
    }

    public static String recentOnlineLabel(boolean online, long lastSeen) {
        if (online) {
            return "";
        }
        return lastSeen > 0 ? String.valueOf(lastSeen) : "";
    }
}
