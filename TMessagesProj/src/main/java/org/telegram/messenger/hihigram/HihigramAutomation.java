package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Automation Studio (new idea 4): condition-based local rule engine.
 * Rules are JSON objects with keyword/regex/chat-type/time conditions, an
 * exception list, and an action (log or templated auto-reply). Anti-spam is
 * enforced with a per-chat cooldown and a daily per-chat counter.
 */
public final class HihigramAutomation {
    public static final String ACTION_LOG = "log";
    public static final String ACTION_REPLY = "reply";
    private static final int MAX_LOG_LINES = 60;
    private static final ConcurrentHashMap<Long, long[]> RATE_STATE = new ConcurrentHashMap<>();

    public static final class Rule {
        public String name = "";
        public boolean enabled = true;
        public String keywords = "";
        public String regex = "";
        public String chatTypes = "private";
        public String excludeKeywords = "";
        public String excludeChats = "";
        public String action = ACTION_LOG;
        public String reply = "";
        public int startHour = 0;
        public int endHour = 24;
    }

    private HihigramAutomation() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AUTOMATION_ENABLED, false);
    }

    public static boolean dryRun() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.AUTOMATION_DRY_RUN, true);
    }

    public static int maxPerChat() {
        try {
            return Math.max(1, Math.min(200, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.AUTOMATION_MAX_PER_CHAT, "20").trim())));
        } catch (Exception e) {
            return 20;
        }
    }

    public static int cooldownSeconds() {
        try {
            return Math.max(0, Math.min(86400, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.AUTOMATION_COOLDOWN, "60").trim())));
        } catch (Exception e) {
            return 60;
        }
    }

    public static String defaultRulesJson() {
        try {
            JSONArray array = new JSONArray();
            JSONObject rule = new JSONObject();
            rule.put("name", "Greeting away reply");
            rule.put("enabled", false);
            rule.put("keywords", "hello,hi,xin chao");
            rule.put("regex", "");
            rule.put("chatTypes", "private");
            rule.put("excludeKeywords", "spam,quang cao");
            rule.put("excludeChats", "");
            rule.put("action", ACTION_REPLY);
            rule.put("reply", "Xin chao, minh dang ban va se phan hoi som.");
            rule.put("startHour", 0);
            rule.put("endHour", 24);
            array.put(rule);
            return array.toString(2);
        } catch (Exception e) {
            return "[]";
        }
    }

    public static List<Rule> parseRules() {
        List<Rule> result = new ArrayList<>();
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.AUTOMATION_RULES, "");
        if (TextUtils.isEmpty(raw)) {
            return result;
        }
        try {
            JSONArray array = new JSONArray(raw.trim());
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                Rule rule = new Rule();
                rule.name = object.optString("name", "Rule " + (i + 1));
                rule.enabled = object.optBoolean("enabled", true);
                rule.keywords = object.optString("keywords", "");
                rule.regex = object.optString("regex", "");
                rule.chatTypes = object.optString("chatTypes", "private");
                rule.excludeKeywords = object.optString("excludeKeywords", "");
                rule.excludeChats = object.optString("excludeChats", "");
                rule.action = object.optString("action", ACTION_LOG);
                rule.reply = object.optString("reply", "");
                rule.startHour = clampHour(object.optInt("startHour", 0), 0);
                rule.endHour = clampHour(object.optInt("endHour", 24), 24);
                result.add(rule);
            }
        } catch (Exception e) {
            FileLog.e("HihigramAutomation: invalid rules JSON", e);
        }
        return result;
    }

    private static int clampHour(int value, int fallback) {
        if (value < 0 || value > 24) {
            return fallback;
        }
        return value;
    }

    /** Returns private/group/channel/bot for the message's chat. */
    public static String chatKind(MessageObject message) {
        if (message == null) {
            return "";
        }
        long dialogId = message.getDialogId();
        MessagesController controller = MessagesController.getInstance(message.currentAccount);
        if (dialogId > 0) {
            TLRPC.User user = controller.getUser(dialogId);
            return user != null && user.bot ? "bot" : "private";
        }
        TLRPC.Chat chat = controller.getChat(-dialogId);
        if (chat == null) {
            return "group";
        }
        if (ChatObject.isChannel(chat) && !chat.megagroup) {
            return "channel";
        }
        return "group";
    }

    private static boolean isQuietHour(Rule rule) {
        if (rule.startHour == rule.endHour) {
            return false;
        }
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (rule.startHour < rule.endHour) {
            return hour >= rule.startHour && hour < rule.endHour;
        }
        // Crosses midnight.
        return hour >= rule.startHour || hour < rule.endHour;
    }

    private static boolean containsCsv(String csv, String needle) {
        if (TextUtils.isEmpty(csv) || TextUtils.isEmpty(needle)) {
            return false;
        }
        String lower = needle.toLowerCase(Locale.ROOT);
        for (String part : csv.split(",")) {
            String value = part.trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty() && lower.contains(value)) {
                return true;
            }
        }
        return false;
    }

    private static boolean typeAllowed(String types, String kind) {
        if (TextUtils.isEmpty(types) || "all".equalsIgnoreCase(types.trim())) {
            return true;
        }
        for (String part : types.split("[|,;]")) {
            String value = part.trim();
            if (value.equalsIgnoreCase(kind)) {
                return true;
            }
            if ("private".equalsIgnoreCase(value) && "bot".equalsIgnoreCase(kind)) {
                return true;
            }
        }
        return false;
    }

    public static Rule findMatchingRule(MessageObject message) {
        if (!isEnabled() || message == null || message.messageOwner == null
                || message.isOutOwner() || message.messageOwner.out) {
            return null;
        }
        String text = message.messageText == null ? "" : message.messageText.toString();
        if (TextUtils.isEmpty(text)) {
            return null;
        }
        String kind = chatKind(message);
        for (Rule rule : parseRules()) {
            if (!rule.enabled) {
                continue;
            }
            if (!typeAllowed(rule.chatTypes, kind)) {
                continue;
            }
            if (containsCsv(rule.excludeChats, String.valueOf(message.getDialogId()))) {
                continue;
            }
            if (containsCsv(rule.excludeKeywords, text)) {
                continue;
            }
            boolean hasCondition = !TextUtils.isEmpty(rule.keywords) || !TextUtils.isEmpty(rule.regex);
            boolean matched = !hasCondition;
            if (!TextUtils.isEmpty(rule.keywords) && containsCsv(rule.keywords, text)) {
                matched = true;
            }
            if (!TextUtils.isEmpty(rule.regex)) {
                try {
                    if (java.util.regex.Pattern.compile(rule.regex,
                            java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE)
                            .matcher(text).find()) {
                        matched = true;
                    }
                } catch (Exception ignored) {
                }
            }
            if (matched) {
                return rule;
            }
        }
        return null;
    }

    private static boolean allowByAntiSpam(long dialogId) {
        long now = System.currentTimeMillis();
        long day = now / 86400000L;
        long cooldownMs = cooldownSeconds() * 1000L;
        long[] state = RATE_STATE.get(dialogId);
        if (state == null) {
            state = new long[]{0L, 0L, day};
            RATE_STATE.put(dialogId, state);
        }
        synchronized (state) {
            if (state[2] != day) {
                state[2] = day;
                state[1] = 0L;
            }
            if (cooldownMs > 0 && now - state[0] < cooldownMs) {
                return false;
            }
            if (state[1] >= maxPerChat()) {
                return false;
            }
            state[0] = now;
            state[1]++;
            return true;
        }
    }

    /**
     * Entry point called from NotificationsController for every incoming message.
     * Returns the rule that matched (or null). Auto-replies are dispatched to the
     * UI thread and never run in channel chats.
     */
    public static Rule handleIncoming(int account, MessageObject message) {
        try {
            Rule rule = findMatchingRule(message);
            if (rule == null) {
                return null;
            }
            final long dialogId = message.getDialogId();
            String kind = chatKind(message);
            HihigramPrefs.setLong(HihigramFeatureKeys.AUTOMATION_LAST_RUN, System.currentTimeMillis());
            if (dryRun()) {
                appendLog("DRY " + rule.name + " -> " + dialogId + " (" + kind + ")");
                return rule;
            }
            if (ACTION_REPLY.equals(rule.action) && !TextUtils.isEmpty(rule.reply)
                    && !"channel".equals(kind) && !isQuietHour(rule)) {
                if (!allowByAntiSpam(dialogId)) {
                    appendLog("RATE " + rule.name + " -> " + dialogId);
                    return rule;
                }
                final int acc = account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT
                        ? account : UserConfig.selectedAccount;
                final String reply = rule.reply;
                appendLog("REPLY " + rule.name + " -> " + dialogId + ": " + reply);
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        SendMessagesHelper.SendMessageParams params =
                                SendMessagesHelper.SendMessageParams.of(reply, dialogId);
                        params.notify = false;
                        SendMessagesHelper.getInstance(acc).sendMessage(params);
                    } catch (Throwable t) {
                        FileLog.e("HihigramAutomation send failed", t);
                    }
                });
            } else {
                appendLog("MATCH " + rule.name + " -> " + dialogId + " (" + kind + ")");
            }
            return rule;
        } catch (Throwable t) {
            FileLog.e("HihigramAutomation failed", t);
            return null;
        }
    }

    public static synchronized void appendLog(String line) {
        String time = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
        String existing = HihigramPrefs.getString(HihigramFeatureKeys.AUTOMATION_LOG, "");
        String updated = time + " " + line + (TextUtils.isEmpty(existing) ? "" : "\n" + existing);
        String[] lines = updated.split("\n");
        if (lines.length > MAX_LOG_LINES) {
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < MAX_LOG_LINES; i++) {
                if (i > 0) {
                    builder.append('\n');
                }
                builder.append(lines[i]);
            }
            updated = builder.toString();
        }
        HihigramPrefs.setString(HihigramFeatureKeys.AUTOMATION_LOG, updated);
    }

    public static void clearLog() {
        HihigramPrefs.setString(HihigramFeatureKeys.AUTOMATION_LOG, "");
        RATE_STATE.clear();
    }

    /** Evaluates a test message in dry-run mode and returns a readable report. */
    public static String testIncoming(int account, String text, String chatType) {
        if (TextUtils.isEmpty(text)) {
            return "Empty message";
        }
        Rule match = null;
        for (Rule rule : parseRules()) {
            if (!rule.enabled || !typeAllowed(rule.chatTypes, chatType)) {
                continue;
            }
            if (containsCsv(rule.excludeKeywords, text)) {
                continue;
            }
            boolean hasCondition = !TextUtils.isEmpty(rule.keywords) || !TextUtils.isEmpty(rule.regex);
            boolean matched = !hasCondition;
            if (!TextUtils.isEmpty(rule.keywords) && containsCsv(rule.keywords, text)) {
                matched = true;
            }
            if (!TextUtils.isEmpty(rule.regex)) {
                try {
                    if (java.util.regex.Pattern.compile(rule.regex,
                            java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text).find()) {
                        matched = true;
                    }
                } catch (Exception ignored) {
                }
            }
            if (matched) {
                match = rule;
                break;
            }
        }
        if (match == null) {
            return "No rule matched";
        }
        return "Matched: " + match.name + " | action=" + match.action
                + (ACTION_REPLY.equals(match.action) ? " | reply=" + match.reply : "");
    }
}
