import android.content.Context;

import com.radolyn.ayugram.controllers.AyuGhostController;
import com.radolyn.ayugram.utils.AyuGhostPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import tw.nekomimi.nekogram.helpers.HihigramAutoRead;
import xyz.nextalone.nagram.NaConfig;

/** Executes the working-tree helper, not a copied/reimplemented auto-read policy. */
public final class AutoReadHelperTest {
    private static final long OWNER = 1001;
    private static final long DID = 42;
    private static int checks;
    private static MessagesController controller;
    private static ChatActivity chat;
    private static TLRPC.TL_dialog dialog;

    private static void check(boolean value, String message) {
        checks++;
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private static int totalReads() {
        int reads = 0;
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            reads += MessagesController.getInstance(account).reads;
        }
        return reads;
    }

    private static void baseline() {
        android.os.Looper.ui = true;
        ApplicationLoader.applicationContext = new Context();
        ApplicationLoader.mainInterfacePaused = false;
        ApplicationLoader.isScreenOn = true;
        SharedConfig.appLocked = false;
        SharedConfig.isWaitingForPasscodeEnter = false;
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            UserConfig.getInstance(account).owner = OWNER + account;
            UserConfig.getInstance(account).active = true;
            MessagesController instance = MessagesController.getInstance(account);
            instance.users.clear();
            instance.chats.clear();
            instance.dialogs_dict.clear();
            instance.reads = 0;
            AyuGhostController.getInstance(account).ghost = false;
            AyuGhostController.getInstance(account).sendRead = true;
            AyuGhostController.getInstance(account).queryCalls = 0;
        }
        UserConfig.selectedAccount = 0;
        AyuGhostPreferences.rules.clear();
        AyuGhostPreferences.queryCalls = 0;
        NaConfig.INSTANCE.getAutoRead().enabled = true;
        NaConfig.INSTANCE.getAutoRead().readCalls = 0;
        NaConfig.INSTANCE.getAutoRead().writeCalls = 0;
        controller = MessagesController.getInstance(0);
        dialog = addUserDialog(0, DID);
        chat = new ChatActivity();
        chat.account = 0;
        chat.did = DID;
        LaunchActivity.active = chat;
        LaunchActivity.top = chat;
        LaunchActivity.drawerOpen = false;
        LaunchActivity.gateCalls = 0;
        LaunchActivity.legacyCalls = 0;
    }

    private static TLRPC.TL_dialog addUserDialog(int account, long did) {
        MessagesController instance = MessagesController.getInstance(account);
        TLRPC.User user = new TLRPC.User();
        user.id = did;
        instance.users.put(did, user);
        TLRPC.TL_dialog result = new TLRPC.TL_dialog();
        result.id = did;
        result.peer = new TLRPC.Peer();
        result.peer.user_id = did;
        result.top_message = 345;
        result.unread_count = 12;
        result.last_message_date = 123;
        instance.dialogs_dict.put(did, result);
        return result;
    }

    private static TLRPC.Chat useGroup() {
        TLRPC.Chat group = new TLRPC.Chat();
        group.id = 77;
        controller.chats.put(77L, group);
        chat.did = -77;
        dialog.id = -77;
        dialog.peer.user_id = 0;
        dialog.peer.chat_id = 77;
        controller.dialogs_dict.remove(DID);
        controller.dialogs_dict.put(-77L, dialog);
        return group;
    }

    private static void setFlag(Object target, String flag) {
        try {
            target.getClass().getField(flag).setBoolean(target, true);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Unknown double flag: " + flag, e);
        }
    }

    private static void blocked(String message) {
        int before = totalReads();
        int unread = dialog.unread_count;
        boolean unreadMark = dialog.unread_mark;
        check(!HihigramAutoRead.markOnOpen(chat, OWNER), message + " must skip");
        check(totalReads() == before, message + " must not call any account's read API");
        check(dialog.unread_count == unread && dialog.unread_mark == unreadMark,
                message + " must preserve local unread count and mark");
    }

    private static Map<TLRPC.Dialog, List<Object>> snapshotDialogs() {
        Map<TLRPC.Dialog, List<Object>> result = new HashMap<>();
        List<TLRPC.Dialog> all = new ArrayList<>();
        all.add(dialog); // Also track the fixture if removed/replaced in the cache.
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            all.addAll(MessagesController.getInstance(account).dialogs_dict.values());
        }
        for (TLRPC.Dialog value : all) {
            if (value != null) {
                result.put(value, List.of(value.id, value.top_message, value.last_message_date,
                        value.unread_count, value.unread_mark, value.peer == null ? List.of()
                                : List.of(value.peer.user_id, value.peer.chat_id, value.peer.channel_id)));
            }
        }
        return result;
    }

    private static List<Map<Long, TLRPC.Dialog>> snapshotCaches() {
        List<Map<Long, TLRPC.Dialog>> result = new ArrayList<>();
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            result.add(new HashMap<>(MessagesController.getInstance(account).dialogs_dict));
        }
        return result;
    }

    private static List<Object> snapshotSettingsAndIdentity() {
        List<Object> result = new ArrayList<>(List.of(UserConfig.selectedAccount,
                NaConfig.INSTANCE.getAutoRead().enabled, NaConfig.INSTANCE.getAutoRead().writeCalls,
                new HashMap<>(AyuGhostPreferences.rules), ApplicationLoader.mainInterfacePaused,
                ApplicationLoader.isScreenOn, SharedConfig.appLocked, SharedConfig.isWaitingForPasscodeEnter));
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            result.add(List.of(UserConfig.getInstance(account).owner, UserConfig.getInstance(account).active,
                    AyuGhostController.getInstance(account).ghost, AyuGhostController.getInstance(account).sendRead));
        }
        return result;
    }

    private static int privacyQueries() {
        int result = AyuGhostPreferences.queryCalls;
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            result += AyuGhostController.getInstance(account).queryCalls;
        }
        return result;
    }

    private static void readiness(ChatActivity target, long expectedOwnerId, boolean expected, String message) {
        Context context = ApplicationLoader.applicationContext;
        Map<String, Map<String, Object>> preferences = context.snapshotPreferences();
        Map<TLRPC.Dialog, List<Object>> dialogs = snapshotDialogs();
        List<Map<Long, TLRPC.Dialog>> caches = snapshotCaches();
        List<Object> settingsAndIdentity = snapshotSettingsAndIdentity();
        int reads = totalReads();
        int edits = context.editCount();
        int applies = context.applyCount();
        int lookups = context.lookups;
        int defaultQueries = NaConfig.INSTANCE.getAutoRead().readCalls;
        int privacyQueries = privacyQueries();
        check(HihigramAutoRead.isReadyOnOpen(target, expectedOwnerId) == expected,
                message + " readiness must be " + expected);
        check(totalReads() == reads, message + " readiness must issue zero reads");
        check(dialogs.equals(snapshotDialogs()) && caches.equals(snapshotCaches()),
                message + " readiness must not mutate cached bounds, peers, unread count or mark");
        check(ApplicationLoader.applicationContext == context && preferences.equals(context.snapshotPreferences())
                        && context.editCount() == edits && context.applyCount() == applies,
                message + " readiness must not edit preferences");
        check(settingsAndIdentity.equals(snapshotSettingsAndIdentity()),
                message + " readiness must not alter default, privacy or account identity");
        check(context.lookups == lookups && NaConfig.INSTANCE.getAutoRead().readCalls == defaultQueries
                        && privacyQueries() == privacyQueries,
                message + " readiness must not consult policy preferences or privacy authorization");
    }

    private static void readiness(boolean expected, String message) {
        readiness(chat, OWNER, expected, message);
    }

    private static void notReady(String message, Runnable change) {
        baseline();
        change.run();
        readiness(false, message);
        blocked(message); // markOnOpen must also protect callers which did not check readiness.
    }

    // The original 276 checks remain, with the two active-fragment cases using the new shared gate.
    private static void policyTests() {
        baseline();
        check(HihigramAutoRead.getOwnerId(-1) == 0 && HihigramAutoRead.getOwnerId(999) == 0,
                "invalid account owner");
        check(HihigramAutoRead.getDialogMode(0, OWNER, DID) == HihigramAutoRead.MODE_INHERIT,
                "new chat inherits");
        for (boolean global : new boolean[]{false, true}) {
            NaConfig.INSTANCE.getAutoRead().enabled = global;
            for (int mode : new int[]{HihigramAutoRead.MODE_INHERIT,
                    HihigramAutoRead.MODE_NEVER, HihigramAutoRead.MODE_READ_ALL}) {
                check(HihigramAutoRead.setDialogMode(0, OWNER, DID, mode), "set valid rule");
                check(HihigramAutoRead.isEnabledForDialog(0, DID)
                                == (mode == HihigramAutoRead.MODE_READ_ALL
                                || (mode == HihigramAutoRead.MODE_INHERIT && global)),
                        "global/mode truth table");
            }
        }
        check(totalReads() == 0, "editing rules never reads");
        check(!HihigramAutoRead.setDialogMode(0, OWNER, DID, 99), "invalid mode");
        check(!HihigramAutoRead.setDialogMode(0, 999, DID, 1), "stale owner write");
        check(!HihigramAutoRead.resetDialogOverrides(0, 999), "stale owner reset");
        check(!HihigramAutoRead.setDefaultEnabled(0, 999, false), "stale owner global default");
        check(!HihigramAutoRead.setDialogMode(1, OWNER + 1, DID, 1), "nonselected account write");
        UserConfig.selectedAccount = 1;
        check(HihigramAutoRead.getDialogMode(1, OWNER + 1, DID) == 0, "account isolation");
        check(HihigramAutoRead.setDialogMode(1, OWNER + 1, DID, 1), "selected other account never rule");
        UserConfig.selectedAccount = 0;
        check(HihigramAutoRead.getDialogMode(0, OWNER, DID) == 2, "other account does not overwrite");
        UserConfig.getInstance(0).owner = 2002;
        check(HihigramAutoRead.getDialogOverrides(0, OWNER).isEmpty(), "stale owner cannot list");
        check(HihigramAutoRead.getDialogMode(0, 2002, DID) == 0, "account-slot reuse owner isolation");
        check(!HihigramAutoRead.setDialogMode(0, OWNER, DID, 1), "old owner callback cannot write");
        check(!HihigramAutoRead.resetDialogOverrides(0, OWNER), "old owner callback cannot reset");
        check(HihigramAutoRead.setDialogMode(0, 2002, DID, 1), "new owner can write own rules");
        check(HihigramAutoRead.resetDialogOverrides(0, 2002), "new owner reset");
        UserConfig.getInstance(0).owner = OWNER;
        check(HihigramAutoRead.getDialogMode(0, OWNER, DID) == 2, "new owner reset preserves old namespace");
        check(HihigramAutoRead.setDialogMode(0, OWNER, -DID, 1), "signed group ID rule");
        check(HihigramAutoRead.getDialogOverrides(0, OWNER).equals(new ArrayList<>(List.of(-DID, DID))),
                "signed ID isolation and list");
        check(HihigramAutoRead.setDialogMode(0, OWNER, DID, 0), "inherit removes override");
        check(HihigramAutoRead.getDialogOverrides(0, OWNER).equals(new ArrayList<>(List.of(-DID))),
                "inherit absent");
        Context.MemoryPreferences preferences = (Context.MemoryPreferences) ApplicationLoader.applicationContext
                .getSharedPreferences("hihigram_autoread_0_" + OWNER, 0);
        preferences.values.put("dialog_42", "corrupt");
        check(HihigramAutoRead.getDialogMode(0, OWNER, DID) == 1
                && !HihigramAutoRead.isEnabledForDialog(0, DID), "corrupt rule fails closed");
        preferences.values.put("dialog_42", 999);
        check(HihigramAutoRead.getDialogMode(0, OWNER, DID) == 1
                && !HihigramAutoRead.isEnabledForDialog(0, DID), "invalid stored mode fails closed");
        check(HihigramAutoRead.getDialogOverrides(0, OWNER).contains(DID), "corrupt explicit rule removable");
        check(HihigramAutoRead.resetDialogOverrides(0, OWNER), "reset valid owner");
        check(HihigramAutoRead.getDialogOverrides(0, OWNER).isEmpty() && HihigramAutoRead.isDefaultEnabled(),
                "reset keeps global default");
        for (long did : new long[]{0, Long.MIN_VALUE, 0x4000000000000007L, 0x2000000000000001L}) {
            check(!HihigramAutoRead.isEnabledForDialog(0, did), "noncloud policy rejected");
            check(!HihigramAutoRead.setDialogMode(0, OWNER, did, 1), "noncloud rules rejected");
        }
        android.os.Looper.ui = false;
        check(!HihigramAutoRead.setDialogMode(0, OWNER, DID, 1)
                && !HihigramAutoRead.resetDialogOverrides(0, OWNER)
                && !HihigramAutoRead.setDefaultEnabled(0, OWNER, false), "off-UI writes rejected");
        check(totalReads() == 0, "preferences never call read API");
    }

    private static void readTests() {
        baseline();
        check(HihigramAutoRead.markOnOpen(chat, OWNER), "eligible cloud read");
        check(totalReads() == 1 && controller.lastDid == DID && controller.lastMax == 345
                        && controller.lastThread == 0 && controller.lastCountDiff == 0 && controller.lastReadNow
                        && controller.lastNegative == 0 && !controller.lastPopup && controller.lastScheduled == 0,
                "exact bounded whole-cloud request");
        check(!HihigramAutoRead.markOnOpen(chat, OWNER) && totalReads() == 1, "already read no second request");
        baseline();
        NaConfig.INSTANCE.getAutoRead().enabled = false;
        blocked("off default");
        check(HihigramAutoRead.setDialogMode(0, OWNER, DID, 2) && HihigramAutoRead.markOnOpen(chat, OWNER),
                "explicit read-all opts in with default off");
        baseline(); HihigramAutoRead.setDialogMode(0, OWNER, DID, 1); blocked("never override");
        baseline(); AyuGhostController.getInstance(0).ghost = true; blocked("ghost mode");
        baseline(); AyuGhostController.getInstance(0).sendRead = false; blocked("disabled read packets");
        baseline(); AyuGhostPreferences.rules.put(DID, 1); blocked("Ayu per-chat forced block");
        baseline();
        AyuGhostController.getInstance(0).ghost = true;
        AyuGhostPreferences.rules.put(DID, 2);
        blocked("Ayu force allow cannot override ghost gate");
        baseline();
        AyuGhostController.getInstance(0).sendRead = false;
        AyuGhostPreferences.rules.put(DID, 2);
        blocked("Ayu force allow cannot override packet gate");
        baseline(); UserConfig.selectedAccount = 1; blocked("account switch");
        baseline(); UserConfig.getInstance(0).owner = 2002; blocked("owner replacement");
        baseline(); UserConfig.getInstance(0).active = false; blocked("logout");
        baseline(); android.os.Looper.ui = false; blocked("background thread");
        baseline(); ApplicationLoader.mainInterfacePaused = true; blocked("background application");
        baseline(); ApplicationLoader.isScreenOn = false; blocked("screen off");
        baseline(); SharedConfig.appLocked = true; blocked("locked app");
        baseline(); SharedConfig.isWaitingForPasscodeEnter = true; blocked("passcode entry");
        for (String flag : new String[]{"isFinished", "paused", "removing", "bubble", "preview", "passive",
                "isInsideContainer", "scheduled", "report", "secret", "isTopic", "threadChat", "botForum",
                "feed", "story", "sheets"}) {
            baseline();
            setFlag(chat, flag);
            blocked(flag);
        }
        baseline(); chat.isFullyVisible = false; blocked("not fully visible");
        baseline(); chat.openAnimationEnded = false; blocked("opening animation");
        baseline(); LaunchActivity.active = null; blocked("no active pane fragment");
        baseline(); LaunchActivity.active = new ChatActivity(); blocked("non-current pane fragment");
        baseline(); chat.navigation.transition = true; blocked("transition");
        baseline(); chat.navigation.swipe = true; blocked("swipe");
        baseline(); chat.navigation.preview = true; blocked("layout preview");
        baseline(); chat.activity = null; blocked("no activity");
        baseline(); chat.activity.finishing = true; blocked("finishing activity");
        baseline(); chat.activity.destroyed = true; blocked("destroyed activity");
        baseline(); chat.mode = 7; blocked("special mode");
        baseline(); chat.topic = 100; blocked("topic ID");
        baseline(); chat.thread = 100; blocked("thread ID");
        baseline(); chat.dialog = new android.app.Dialog(); chat.dialog.showing = true; blocked("visible modal");
        baseline(); chat.view = null; blocked("no view");
        baseline(); chat.view.attached = false; blocked("detached view");
        baseline(); chat.view.shown = false; blocked("hidden view");
        baseline(); chat.view.focused = false; blocked("unfocused window");
        baseline(); controller.users.clear(); blocked("unknown peer");
        baseline(); controller.getUser(DID).min = true; blocked("partial peer");
        baseline(); controller.getUser(DID).deleted = true; blocked("deleted user");
        baseline(); controller.getUser(DID).reply = true; blocked("replies special user");
        baseline(); controller.getUser(DID).anonymous = true; blocked("anonymous special user");
        baseline(); controller.getUser(DID).botForum = true; blocked("bot forum");
        baseline(); controller.dialogs_dict.clear(); blocked("no dialog state");
        baseline(); controller.dialogs_dict.put(DID, new TLRPC.TL_dialogFolder()); blocked("not a normal dialog");
        baseline(); dialog.id = 43; blocked("mismatching dialog");
        baseline(); dialog.peer.user_id = 43; blocked("mismatching peer");
        for (int max : new int[]{-5, 0, Integer.MAX_VALUE}) {
            baseline();
            dialog.top_message = max;
            blocked("invalid server top ID " + max);
        }
        baseline(); dialog.unread_count = 0; blocked("no unread history");
        baseline();
        dialog.unread_count = 0;
        dialog.unread_mark = true;
        check(HihigramAutoRead.markOnOpen(chat, OWNER), "manual unread mark cleared");
        baseline();
        dialog.last_message_date = -1;
        check(HihigramAutoRead.markOnOpen(chat, OWNER) && controller.lastDate == 0, "nonnegative date");
        for (String flag : new String[]{"forum", "mono", "community", "left", "kicked", "deactivated", "min"}) {
            baseline();
            setFlag(useGroup(), flag);
            blocked("group " + flag);
        }
        baseline();
        useGroup();
        check(HihigramAutoRead.markOnOpen(chat, OWNER) && controller.lastDid == -77,
                "normal joined group supported");
        baseline();
        TLRPC.Chat channel = useGroup();
        channel.channel = true;
        channel.access_hash = 0;
        dialog.peer.chat_id = 0;
        dialog.peer.channel_id = 77;
        blocked("channel without access hash");
        baseline(); chat.did = 0x4000000000000007L; blocked("encoded secret dialog");
        baseline(); chat.did = 0x2000000000000001L; blocked("encoded folder dialog");
        baseline(); check(!HihigramAutoRead.markOnOpen(null, OWNER), "null chat skipped");
    }

    private static void callContractTests() {
        baseline();
        TLRPC.TL_dialog unopened = addUserDialog(0, 43);
        TLRPC.TL_dialog otherAccount = addUserDialog(1, DID);
        check(HihigramAutoRead.markOnOpen(chat, OWNER), "explicit eligible call reads");
        check(totalReads() == 1, "one call hands off exactly one read");
        check(unopened.unread_count == 12 && otherAccount.unread_count == 12,
                "no unread sweep of unopened chats or other accounts");
        dialog.unread_count = 3;
        dialog.top_message = 350;
        check(totalReads() == 1 && dialog.unread_count == 3, "new unread state alone does not invoke helper");
        check(HihigramAutoRead.markOnOpen(chat, OWNER), "second explicit call can read again");
        check(totalReads() == 2 && controller.lastMax == 350,
                "no helper-owned once-per-open deduplication; parent owns lifecycle attempts");
        check(unopened.unread_count == 12 && otherAccount.unread_count == 12,
                "repeated calls still leave unopened dialogs alone");

        baseline();
        AyuGhostController.getInstance(0).ghost = true;
        blocked("privacy skip schedules no retry");
        AyuGhostController.getInstance(0).ghost = false;
        check(totalReads() == 0 && dialog.unread_count == 12,
                "clearing privacy flag without an explicit call does not read");
        check(HihigramAutoRead.markOnOpen(chat, OWNER) && totalReads() == 1,
                "only a fresh explicit call can read after privacy skip");

        baseline();
        unopened = addUserDialog(0, 43);
        otherAccount = addUserDialog(1, DID);
        dialog.unread_mark = true;
        check(HihigramAutoRead.setDefaultEnabled(0, OWNER, false), "guarded default write");
        check(HihigramAutoRead.setDialogMode(0, OWNER, DID, HihigramAutoRead.MODE_READ_ALL), "save opt-in rule");
        check(HihigramAutoRead.isEnabledForDialog(0, DID), "policy lookup alone resolves opt-in");
        check(HihigramAutoRead.getDialogOverrides(0, OWNER).contains(DID), "rule listing alone");
        check(HihigramAutoRead.setDialogMode(0, OWNER, DID, HihigramAutoRead.MODE_INHERIT), "remove rule");
        check(HihigramAutoRead.setDialogMode(0, OWNER, DID, HihigramAutoRead.MODE_NEVER), "save never rule");
        check(HihigramAutoRead.resetDialogOverrides(0, OWNER), "reset rules");
        check(HihigramAutoRead.setDefaultEnabled(0, OWNER, true), "restore shared default");
        check(totalReads() == 0, "all preference writes, reset, removal, and lookups issue zero reads");
        check(dialog.unread_count == 12 && dialog.unread_mark && unopened.unread_count == 12
                        && otherAccount.unread_count == 12,
                "editing preferences preserves every fixture's unread state");

        baseline(); chat.navigation = null; blocked("no parent layout short-circuits safely");
        baseline(); dialog.peer = null; blocked("missing peer");
        baseline(); useGroup().migrated_to = new Object(); blocked("migrated group");
    }

    private static void readinessTests() {
        baseline();
        addUserDialog(0, 43).unread_mark = true;
        addUserDialog(1, DID).unread_mark = true;
        dialog.unread_mark = true;
        check(HihigramAutoRead.setDialogMode(0, OWNER, 43, HihigramAutoRead.MODE_NEVER),
                "seed an unrelated override before readiness");
        readiness(true, "eligible cached unread dialog");
        readiness(true, "repeated readiness query");
        check(LaunchActivity.gateCalls == 2 && LaunchActivity.legacyCalls == 0,
                "readiness delegates to shared gate, not legacy top");

        for (String flag : new String[]{"isFinished", "finishing", "paused", "removing", "bubble", "preview",
                "passive", "isInsideContainer", "scheduled", "report", "secret", "isTopic", "threadChat",
                "botForum", "feed", "story", "sheets"}) {
            notReady("readiness " + flag, () -> setFlag(chat, flag));
        }
        notReady("unselected account", () -> UserConfig.selectedAccount = 1);
        notReady("replaced owner", () -> UserConfig.getInstance(0).owner = 2002);
        notReady("logged-out owner", () -> UserConfig.getInstance(0).active = false);
        notReady("owner ID missing", () -> UserConfig.getInstance(0).owner = 0);
        notReady("not on UI thread", () -> android.os.Looper.ui = false);
        notReady("background app", () -> ApplicationLoader.mainInterfacePaused = true);
        notReady("screen off", () -> ApplicationLoader.isScreenOn = false);
        notReady("locked app", () -> SharedConfig.appLocked = true);
        notReady("passcode entry", () -> SharedConfig.isWaitingForPasscodeEnter = true);
        notReady("not fully visible", () -> chat.isFullyVisible = false);
        notReady("open animation pending", () -> chat.openAnimationEnded = false);
        notReady("no active pane", () -> LaunchActivity.active = null);
        notReady("covered by another pane fragment", () -> LaunchActivity.active = new ChatActivity());
        notReady("drawer open", () -> LaunchActivity.drawerOpen = true);
        notReady("navigation transition", () -> chat.navigation.transition = true);
        notReady("navigation swipe", () -> chat.navigation.swipe = true);
        notReady("navigation preview", () -> chat.navigation.preview = true);
        notReady("no parent layout", () -> chat.navigation = null);
        notReady("no parent activity", () -> chat.activity = null);
        notReady("foreign popup activity", () -> chat.activity = new android.app.Activity());
        notReady("activity finishing", () -> chat.activity.finishing = true);
        notReady("activity destroyed", () -> chat.activity.destroyed = true);
        notReady("special chat mode", () -> chat.mode = 7);
        notReady("nonzero topic ID", () -> chat.topic = 100);
        notReady("nonzero thread ID", () -> chat.thread = 100);
        notReady("visible modal", () -> {
            chat.dialog = new android.app.Dialog();
            chat.dialog.showing = true;
        });
        notReady("missing view", () -> chat.view = null);
        notReady("detached view", () -> chat.view.attached = false);
        notReady("hidden view", () -> chat.view.shown = false);
        notReady("unfocused window", () -> chat.view.focused = false);
        check(LaunchActivity.isHihigramActiveFragment(chat),
                "structural shared gate does not substitute for helper's focus check");
        for (int account : new int[]{-1, UserConfig.MAX_ACCOUNT_COUNT}) {
            notReady("invalid account " + account, () -> {
                chat.account = account;
                UserConfig.selectedAccount = account;
            });
        }
        for (long expectedOwner : new long[]{0, -1, OWNER + 1}) {
            baseline();
            readiness(chat, expectedOwner, false, "invalid/stale captured owner " + expectedOwner);
            check(!HihigramAutoRead.markOnOpen(chat, expectedOwner) && totalReads() == 0
                            && dialog.unread_count == 12,
                    "mark also rejects invalid/stale captured owner");
        }
        baseline();
        readiness(null, OWNER, false, "null chat");

        notReady("cache missing", () -> controller.dialogs_dict.clear());
        notReady("null cached value", () -> controller.dialogs_dict.put(DID, null));
        notReady("cached folder instead of TL_dialog", () -> {
            TLRPC.TL_dialogFolder folder = new TLRPC.TL_dialogFolder();
            folder.id = DID;
            folder.peer = dialog.peer;
            folder.top_message = dialog.top_message;
            controller.dialogs_dict.put(DID, folder);
        });
        notReady("mismatching cached dialog ID", () -> dialog.id = 43);
        notReady("missing cached peer", () -> dialog.peer = null);
        notReady("empty cached peer", () -> dialog.peer.user_id = 0);
        notReady("mismatching cached peer", () -> dialog.peer.user_id = 43);
        for (int max : new int[]{Integer.MIN_VALUE, -5, -1, Integer.MAX_VALUE}) {
            notReady("invalid cached top " + max, () -> dialog.top_message = max);
        }
        notReady("zero top with unread history", () -> dialog.top_message = 0);
        notReady("zero top with manual unread mark", () -> {
            dialog.top_message = 0;
            dialog.unread_count = 0;
            dialog.unread_mark = true;
        });

        for (int max : new int[]{1, Integer.MAX_VALUE - 1}) {
            baseline();
            dialog.top_message = max;
            readiness(true, "positive bounded server top " + max);
            check(HihigramAutoRead.markOnOpen(chat, OWNER) && totalReads() == 1 && controller.lastMax == max,
                    "positive server top is passed exactly once, without sentinel expansion");
        }
        baseline();
        dialog.unread_count = 0;
        readiness(true, "already-read cached history is terminally ready");
        blocked("already-read cached history");
        baseline();
        dialog.unread_count = 0;
        dialog.unread_mark = true;
        readiness(true, "positive top with manual unread mark");
        check(HihigramAutoRead.markOnOpen(chat, OWNER) && totalReads() == 1 && !dialog.unread_mark,
                "mark, not readiness, clears manual unread state");
        for (int unread : new int[]{0, -1}) {
            baseline();
            dialog.top_message = 0;
            dialog.unread_count = unread;
            readiness(true, "empty cached chat with unread count " + unread);
            blocked("empty ready chat cannot issue a zero-ID read");
            dialog.top_message = 350;
            dialog.unread_count = 2;
            check(totalReads() == 0 && dialog.unread_count == 2,
                    "arrivals alone after empty-ready attempt cannot trigger reads");
            readiness(true, "later arrivals do not make readiness issue a read");
        }
        baseline();
        useGroup();
        readiness(true, "signed joined-group cached peer");
        check(HihigramAutoRead.markOnOpen(chat, OWNER) && totalReads() == 1 && controller.lastDid == -77,
                "signed group mark after readiness");
        notReady("mismatching signed group peer", () -> {
            useGroup();
            dialog.peer.chat_id = 78;
        });
        baseline();
        useGroup().channel = true;
        dialog.peer.chat_id = 0;
        dialog.peer.channel_id = 77;
        readiness(true, "joined channel cached peer");
        check(HihigramAutoRead.markOnOpen(chat, OWNER) && totalReads() == 1 && controller.lastDid == -77,
                "joined channel uses bounded non-topic read");

        Map<String, Runnable> authorizationSkips = new LinkedHashMap<>();
        authorizationSkips.put("default disabled", () -> NaConfig.INSTANCE.getAutoRead().enabled = false);
        authorizationSkips.put("never rule", () ->
                HihigramAutoRead.setDialogMode(0, OWNER, DID, HihigramAutoRead.MODE_NEVER));
        authorizationSkips.put("corrupt explicit rule", () -> {
            Context.MemoryPreferences preferences = (Context.MemoryPreferences) ApplicationLoader.applicationContext
                    .getSharedPreferences("hihigram_autoread_0_" + OWNER, 0);
            preferences.values.put("dialog_42", "corrupt");
        });
        authorizationSkips.put("ghost mode", () -> AyuGhostController.getInstance(0).ghost = true);
        authorizationSkips.put("read packets disabled", () -> AyuGhostController.getInstance(0).sendRead = false);
        authorizationSkips.put("Ayu per-chat forced block", () -> AyuGhostPreferences.rules.put(DID, 1));
        authorizationSkips.put("uncached user details", () -> controller.users.clear());
        authorizationSkips.put("deleted user details", () -> controller.getUser(DID).deleted = true);
        authorizationSkips.put("forum peer", () -> useGroup().forum = true);
        for (Map.Entry<String, Runnable> entry : authorizationSkips.entrySet()) {
            baseline();
            entry.getValue().run();
            readiness(true, entry.getKey() + " does not defer the open attempt");
            blocked(entry.getKey() + " still prevents an actual read");
        }

        baseline();
        NaConfig.INSTANCE.getAutoRead().enabled = false;
        readiness(true, "policy-off chat is ready before authorization");
        blocked("policy-off single mark attempt");
        check(HihigramAutoRead.setDialogMode(0, OWNER, DID, HihigramAutoRead.MODE_READ_ALL),
                "later settings edit can enable policy");
        readiness(true, "later policy opt-in only answers readiness");
        check(totalReads() == 0 && dialog.unread_count == 12,
                "policy edit after skipped mark does not schedule another mark");
        baseline();
        AyuGhostController.getInstance(0).ghost = true;
        readiness(true, "ghost-on chat is ready before authorization");
        blocked("privacy-off single mark attempt");
        AyuGhostController.getInstance(0).ghost = false;
        readiness(true, "later privacy change only answers readiness");
        check(totalReads() == 0 && dialog.unread_count == 12,
                "privacy change after skipped mark does not schedule another mark");

        baseline();
        readiness(true, "eligible readiness snapshot before focus loss");
        chat.view.focused = false;
        blocked("mark rechecks focus rather than trusting an earlier ready result");
        baseline();
        readiness(true, "eligible readiness snapshot before owner replacement");
        UserConfig.getInstance(0).owner = 2002;
        blocked("mark rechecks owner rather than trusting an earlier ready result");
        baseline();
        readiness(true, "eligible readiness snapshot before cache invalidation");
        dialog.top_message = Integer.MAX_VALUE;
        blocked("mark rechecks cached bound rather than trusting an earlier ready result");
    }

    private static void paneGateTests() {
        baseline();
        // The real LaunchActivity chooses the active pane; the double supplies that result only.
        LaunchActivity.top = new ChatActivity();
        readiness(true, "right-pane chat active while legacy primary-pane top differs");
        check(LaunchActivity.gateCalls == 1 && LaunchActivity.legacyCalls == 0,
                "split-pane readiness uses shared active-fragment API");
        check(HihigramAutoRead.markOnOpen(chat, OWNER) && totalReads() == 1,
                "eligible right-pane chat can read even when legacy top differs");
        check(LaunchActivity.gateCalls == 2 && LaunchActivity.legacyCalls == 0,
                "mark repeats shared gate, never legacy comparison");
        baseline();
        LaunchActivity.top = chat;
        LaunchActivity.active = new ChatActivity();
        readiness(false, "legacy top match cannot override inactive pane");
        blocked("shared pane owner takes precedence over legacy top");
        check(LaunchActivity.gateCalls == 2 && LaunchActivity.legacyCalls == 0,
                "inactive-pane readiness and mark both use shared gate");
        baseline();
        LaunchActivity.top = null;
        readiness(true, "active pane does not require legacy primary top");
        check(HihigramAutoRead.markOnOpen(chat, OWNER) && totalReads() == 1
                        && LaunchActivity.legacyCalls == 0,
                "legacy null top cannot disable an authorized active pane");
        baseline();
        readiness(true, "pane owner before coverage change");
        LaunchActivity.active = new ChatActivity();
        blocked("mark rechecks active pane after readiness");
    }

    public static void main(String[] args) {
        policyTests();
        readTests();
        int originalChecks = checks;
        callContractTests();
        int callChecks = checks - originalChecks;
        readinessTests();
        paneGateTests();
        System.out.println("PASS: " + originalChecks + " original helper checks + "
                + callChecks + " call-contract checks + " + (checks - originalChecks - callChecks)
                + " readiness/gate checks (" + checks + " total).");
        System.out.println("Real helper, in-memory doubles: readiness is mutation-free and separate from "
                + "policy/privacy; pane-aware gate respected; bounded single-call reads; rule editing never reads.");
        System.out.println("Helper suite uses screen/gate doubles; runner separately tests two extracted ChatActivity methods.");
    }
}
