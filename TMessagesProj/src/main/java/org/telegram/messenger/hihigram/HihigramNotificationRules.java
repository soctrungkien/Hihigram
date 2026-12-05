package org.telegram.messenger.hihigram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;

import xyz.nextalone.nagram.NaConfig;

/** Local notification filters. These never enable a notification that Telegram has muted. */
public final class HihigramNotificationRules {
    public static final int INHERIT = -1;
    public static final int ALL = 0;
    public static final int MENTIONS = 1;
    public static final int KEYWORDS = 2;
    public static final int MENTIONS_OR_KEYWORDS = 3;
    public static final int MAX_CHAT_OVERRIDES = 256;

    private static final String CHAT_PREFIX = "chat_rule_";
    private static final HihigramNotificationRules[] instances = new HihigramNotificationRules[UserConfig.MAX_ACCOUNT_COUNT];
    private final int account;
    private final long ownerId;
    private final SharedPreferences preferences;
    private final KeywordReminders keywords;
    private volatile boolean invalidated;

    private HihigramNotificationRules(int account) {
        this.account = account;
        ownerId = UserConfig.getInstance(account).getClientUserId();
        preferences = ApplicationLoader.applicationContext.getSharedPreferences(
                "hihigram_notifications_" + account + "_" + ownerId, Context.MODE_PRIVATE);
        keywords = new KeywordReminders(this);
    }

    public static synchronized HihigramNotificationRules forAccount(int account) {
        long ownerId = UserConfig.getInstance(account).getClientUserId();
        HihigramNotificationRules rules = instances[account];
        if (rules == null || rules.invalidated || rules.ownerId != ownerId) {
            if (rules != null) {
                rules.invalidated = true;
                rules.keywords.clearActiveHighlights();
            }
            instances[account] = rules = new HihigramNotificationRules(account);
        }
        return rules;
    }

    /** Invalidate stale screens and in-memory highlights when this account logs out. */
    public static synchronized void onAccountCleanup(int account) {
        HihigramNotificationRules rules = instances[account];
        if (rules != null) {
            rules.invalidated = true;
            rules.keywords.clearActiveHighlights();
            instances[account] = null;
        }
    }

    public KeywordReminders keywords() {
        return keywords;
    }

    /** A screen or queued operation from a previous login must not read/write the new owner's data. */
    public boolean isCurrentOwner() {
        UserConfig config = UserConfig.getInstance(account);
        return !invalidated && ownerId != 0 && config.isClientActivated() && config.getClientUserId() == ownerId;
    }

    public long getOwnerId() {
        return ownerId;
    }

    int account() {
        return account;
    }

    SharedPreferences preferences() {
        return preferences;
    }

    /** The owner-scoped opt-in is authoritative; legacy global flags cannot enable or disable it. */
    public boolean isEnabled() {
        return isCurrentOwner() && preferences.getBoolean("rules_enabled", false);
    }

    public void setEnabled(boolean enabled) {
        if (isCurrentOwner()) {
            preferences.edit().putBoolean("rules_enabled", enabled).apply();
        }
    }

    public int getDefaultRule() {
        return isCurrentOwner() ? validRule(preferences.getInt("default_rule", ALL), ALL) : ALL;
    }

    public void setDefaultRule(int rule) {
        if (isCurrentOwner()) {
            preferences.edit().putInt("default_rule", validRule(rule, ALL)).apply();
        }
    }

    public int getChatRule(long dialogId) {
        return isCurrentOwner() ? validRule(preferences.getInt(CHAT_PREFIX + dialogId, INHERIT), INHERIT) : INHERIT;
    }

    public int getEffectiveRule(long dialogId) {
        int rule = getChatRule(dialogId);
        return rule == INHERIT ? getDefaultRule() : rule;
    }

    /** Returns false if a new exception would exceed the bounded local exception list. */
    public boolean setChatRule(long dialogId, int rule) {
        if (!isCurrentOwner() || dialogId == 0) {
            return false;
        }
        rule = validRule(rule, INHERIT);
        String key = CHAT_PREFIX + dialogId;
        if (rule == INHERIT) {
            preferences.edit().remove(key).apply();
        } else {
            if (!preferences.contains(key) && getChatOverrides().size() >= MAX_CHAT_OVERRIDES) {
                return false;
            }
            preferences.edit().putInt(key, rule).apply();
        }
        return true;
    }

    public ArrayList<Long> getChatOverrides() {
        ArrayList<Long> dialogs = new ArrayList<>();
        if (!isCurrentOwner()) {
            return dialogs;
        }
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            if (!entry.getKey().startsWith(CHAT_PREFIX) || !(entry.getValue() instanceof Integer)
                    || validRule((Integer) entry.getValue(), INHERIT) == INHERIT) {
                continue;
            }
            try {
                long id = Long.parseLong(entry.getKey().substring(CHAT_PREFIX.length()));
                if (id != 0) {
                    dialogs.add(id);
                }
            } catch (NumberFormatException ignored) {
                // Ignore a malformed local preference rather than preventing notification delivery.
            }
        }
        Collections.sort(dialogs);
        return dialogs;
    }

    public boolean shouldAllow(MessageObject message) {
        if (message == null || message.messageOwner == null || message.currentAccount != account) {
            return false;
        }
        // Authentication, login codes and security service messages are never filtered by this feature.
        if (isSecurityAlert(message)) {
            return true;
        }
        if (NaConfig.INSTANCE.getHideReactionNotifications().Bool()
                && (message.isReactionPush || message.isStoryReactionPush)) {
            return false;
        }
        if (!isEnabled() || !isIncomingRuleMessage(message, ownerId)) {
            return true;
        }
        int rule = getEffectiveRule(message.getDialogId());
        if (rule == ALL) {
            return true;
        }
        boolean mention = message.messageOwner.mentioned;
        if (rule == MENTIONS) {
            return mention;
        }
        if (rule == MENTIONS_OR_KEYWORDS && mention) {
            return true;
        }
        // Keyword filtering is independent of the optional keyword-alert label switch.
        return KeywordReminders.matches(this, message);
    }

    public static boolean isSecurityAlert(MessageObject message) {
        if (message == null || message.messageOwner == null) {
            return false;
        }
        long dialogId = message.getDialogId();
        return message.isOauthPush || dialogId == UserObject.OAUTH || dialogId == UserObject.VERIFY
                || dialogId == 777000L
                || message.messageOwner.action instanceof TLRPC.TL_messageActionLoginUnknownLocation;
    }

    static boolean isIncomingRuleMessage(MessageObject message, long ownerId) {
        return message != null && message.messageOwner != null && ownerId != 0
                && !message.isOutOwner() && !message.messageOwner.out
                && message.getDialogId() != ownerId && message.getFromChatId() != ownerId
                && !message.messageOwner.from_scheduled && !message.scheduled && !message.scheduledSent
                && !message.isImportedForward()
                && !DialogObject.isEncryptedDialog(message.getDialogId())
                && !message.isReactionPush && !message.isStoryReactionPush
                && !message.isStoryPush && !message.isStoryPushHidden && !message.isLiveStoryPush
                && !message.isStoryMentionPush && !message.isOauthPush;
    }

    private static int validRule(int rule, int fallback) {
        return rule >= ALL && rule <= MENTIONS_OR_KEYWORDS ? rule : fallback;
    }
}
