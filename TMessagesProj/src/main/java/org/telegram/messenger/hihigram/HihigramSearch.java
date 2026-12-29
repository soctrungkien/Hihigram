package org.telegram.messenger.hihigram;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalizes search input so usernames, numeric Telegram ids and public
 * t.me/telegram.me links can all be typed into the search field.
 */
public final class HihigramSearch {
    private static final Pattern PROFILE_LINK = Pattern.compile(
            "^(?:https?://)?(?:www\\.)?(?:t\\.me|telegram\\.me|telegram\\.dog)/(?:s/)?([A-Za-z][A-Za-z0-9_]{3,31}|[0-9]{5,19})(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    private HihigramSearch() {
    }

    /** Returns the username/id to send to the server, or an empty string when unusable. */
    public static String normalizeQuery(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return "";
        }
        Matcher matcher = PROFILE_LINK.matcher(value);
        if (matcher.matches()) {
            return matcher.group(1);
        }
        if (value.startsWith("@")) {
            String username = value.substring(1).trim();
            if (isUsername(username) || HihigramUid.isUid(username)) {
                return username;
            }
        }
        return value;
    }

    public static boolean isUsername(String value) {
        if (value == null || value.length() < 4 || value.length() > 32) {
            return false;
        }
        if (!Character.isLetter(value.charAt(0))) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_')) {
                return false;
            }
        }
        return true;
    }

    /** Parses a numeric Telegram user id typed directly or as a t.me/123 link. */
    public static long parseUidQuery(String raw) {
        if (raw == null) {
            return 0;
        }
        String value = normalizeQuery(raw);
        if (value.length() < 5 || value.length() > 19) {
            return 0;
        }
        return HihigramUid.parseUid(value);
    }
}
