package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * Keyword alerts decorate an already eligible Telegram notification, never post a second one.
 * No alarm, network request, automatic message, or mute override is involved.
 */
public final class KeywordReminders {
    public static final int MAX_KEYWORDS = 64;
    public static final int MAX_KEYWORD_LENGTH = 96;
    public static final int MAX_INPUT_LENGTH = 8192;
    private static final int MAX_MESSAGE_LENGTH = 32768;
    private static final int MAX_RECENT_MESSAGES = 256;
    private static final int MAX_NEW_MESSAGE_AGE = 5 * 60;

    private final HihigramNotificationRules rules;
    private final LinkedHashSet<String> highlightedMessages = new LinkedHashSet<>();
    private final LinkedHashSet<String> seenMessages = new LinkedHashSet<>();
    private String cachedSource;
    private List<String> cachedKeywords = Collections.emptyList();
    private boolean seenLoaded;

    KeywordReminders(HihigramNotificationRules rules) {
        this.rules = rules;
    }

    public static KeywordReminders forAccount(int account) {
        return HihigramNotificationRules.forAccount(account).keywords();
    }

    public boolean isEnabled() {
        return rules.isCurrentOwner() && rules.preferences().getBoolean("keyword_alerts_enabled", false);
    }

    public synchronized void setEnabled(boolean enabled) {
        if (!rules.isCurrentOwner()) {
            return;
        }
        if (enabled && !isEnabled()) {
            rules.preferences().edit().putInt("keyword_alerts_since", ConnectionsManager.getInstance(rules.account()).getCurrentTime()).apply();
        }
        rules.preferences().edit().putBoolean("keyword_alerts_enabled", enabled).apply();
        highlightedMessages.clear();
    }

    public String getKeywordsText() {
        return rules.isCurrentOwner() ? rules.preferences().getString("keywords", "") : "";
    }

    public synchronized List<String> getKeywords() {
        String source = getKeywordsText();
        if (!source.equals(cachedSource)) {
            cachedSource = source;
            cachedKeywords = Collections.unmodifiableList(normalizeKeywords(source));
        }
        return cachedKeywords;
    }

    public synchronized boolean setKeywords(CharSequence input) {
        if (!rules.isCurrentOwner() || !isValidInput(input)) {
            return false;
        }
        rules.preferences().edit().putString("keywords", join(normalizeKeywords(input))).apply();
        highlightedMessages.clear();
        return true;
    }

    /** One literal phrase per line; NFC, locale-independent lowercase, whitespace collapse, dedup. */
    public static ArrayList<String> normalizeKeywords(CharSequence input) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        if (input == null) {
            return new ArrayList<>();
        }
        String source = input.subSequence(0, Math.min(input.length(), MAX_INPUT_LENGTH)).toString();
        for (String line : source.split("\\r\\n|[\\n\\r\\u2028\\u2029]")) {
            String keyword = normalizeText(line);
            if (!keyword.isEmpty() && keyword.codePointCount(0, keyword.length()) <= MAX_KEYWORD_LENGTH) {
                result.add(keyword);
                if (result.size() == MAX_KEYWORDS) {
                    break;
                }
            }
        }
        return new ArrayList<>(result);
    }

    public static boolean isValidInput(CharSequence input) {
        if (input == null) {
            return true;
        }
        if (input.length() > MAX_INPUT_LENGTH) {
            return false;
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String line : input.toString().split("\\r\\n|[\\n\\r\\u2028\\u2029]")) {
            String keyword = normalizeText(line);
            if (keyword.codePointCount(0, keyword.length()) > MAX_KEYWORD_LENGTH) {
                return false;
            }
            if (!keyword.isEmpty()) {
                unique.add(keyword);
                if (unique.size() > MAX_KEYWORDS) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean containsKeyword(CharSequence text, List<String> normalizedKeywords) {
        if (text == null || normalizedKeywords == null || normalizedKeywords.isEmpty()) {
            return false;
        }
        String normalized = normalizeText(text.subSequence(0, Math.min(text.length(), MAX_MESSAGE_LENGTH)).toString());
        int count = Math.min(normalizedKeywords.size(), MAX_KEYWORDS);
        for (int i = 0; i < count; i++) {
            String keyword = normalizedKeywords.get(i);
            if (keyword != null && !keyword.isEmpty() && normalized.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    static boolean matches(HihigramNotificationRules rules, MessageObject message) {
        if (!rules.isCurrentOwner() || !HihigramNotificationRules.isIncomingRuleMessage(message, rules.getOwnerId())
                || message.currentAccount != rules.account() || HihigramNotificationRules.isSecurityAlert(message)
                || message.messageOwner.action != null && !(message.messageOwner.action instanceof TLRPC.TL_messageActionEmpty)) {
            return false;
        }
        // FCM media/album/service placeholders can contain generated text or names, not a caption.
        // Only the ordinary text push templates prove that messageOwner.message is actual text.
        if (message.isFcmMessage() && !hasFcmTextBody(message)) {
            return false;
        }
        return containsKeyword(message.messageOwner.message, rules.keywords().getKeywords());
    }

    private static boolean hasFcmTextBody(MessageObject message) {
        if (message.localType != 1 || TextUtils.isEmpty(message.messageOwner.message)) {
            return false;
        }
        String formatted = message.localUserName != null
                ? LocaleController.formatString(R.string.NotificationMessageGroupText,
                message.localUserName, message.localName, message.messageOwner.message)
                : LocaleController.formatString(R.string.NotificationMessageText,
                message.localName, message.messageOwner.message);
        return TextUtils.equals(formatted, message.messageText);
    }

    /** Called only for a NEW message accepted by the normal notification and rule/mute checks. */
    public synchronized void onNewMessage(MessageObject message) {
        if (!isEnabled() || message == null || message.messageOwner == null
                || message.localEdit || message.messageOwner.edit_date != 0 || message.getId() <= 0
                || !matches(rules, message)) {
            return;
        }
        int now = ConnectionsManager.getInstance(rules.account()).getCurrentTime();
        int date = message.messageOwner.date;
        if (date <= 0 || date < now - MAX_NEW_MESSAGE_AGE || date > now + 60
                || date < rules.preferences().getInt("keyword_alerts_since", 0)) {
            return;
        }
        loadSeenMessages();
        String key = messageKey(message);
        if (!seenMessages.add(key)) {
            return;
        }
        trim(seenMessages);
        rules.preferences().edit().putString("keyword_seen", join(new ArrayList<>(seenMessages))).apply();
        highlightedMessages.add(key);
        trim(highlightedMessages);
    }

    public synchronized boolean isHighlighted(MessageObject message) {
        return isEnabled() && message != null && message.messageOwner != null
                && !message.localEdit && message.messageOwner.edit_date == 0
                && highlightedMessages.contains(messageKey(message)) && matches(rules, message);
    }

    /** Restored unread messages are history, not fresh keyword alerts. */
    public synchronized void clearActiveHighlights() {
        highlightedMessages.clear();
    }

    private void loadSeenMessages() {
        if (seenLoaded) {
            return;
        }
        seenLoaded = true;
        String stored = rules.preferences().getString("keyword_seen", "");
        if (stored.length() <= 32768) {
            for (String key : stored.split("\\n")) {
                if (!key.isEmpty()) {
                    seenMessages.add(key);
                    trim(seenMessages);
                }
            }
        }
    }

    private static String messageKey(MessageObject message) {
        return message.getDialogId() + ":" + message.getId() + ":" + message.messageOwner.date;
    }

    private static void trim(LinkedHashSet<String> messages) {
        while (messages.size() > MAX_RECENT_MESSAGES) {
            messages.remove(messages.iterator().next());
        }
    }

    private static String join(List<String> lines) {
        StringBuilder result = new StringBuilder();
        for (String line : lines) {
            if (result.length() > 0) {
                result.append('\n');
            }
            result.append(line);
        }
        return result.toString();
    }

    private static String normalizeText(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        StringBuilder result = new StringBuilder(normalized.length());
        boolean space = false;
        for (int offset = 0; offset < normalized.length();) {
            int codePoint = normalized.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) {
                space = result.length() > 0;
            } else if (!Character.isISOControl(codePoint) && Character.getType(codePoint) != Character.FORMAT) {
                if (space) {
                    result.append(' ');
                    space = false;
                }
                result.appendCodePoint(codePoint);
            }
        }
        return result.toString();
    }
}
