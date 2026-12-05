import android.content.Context;
import android.os.Looper;
import android.os.SystemClock;

import com.radolyn.ayugram.controllers.AyuGhostController;
import com.radolyn.ayugram.utils.AyuGhostPreferences;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ExtractedChatAutoRead;
import org.telegram.ui.LaunchActivity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import tw.nekomimi.nekogram.helpers.HihigramAutoRead;
import xyz.nextalone.nagram.NaConfig;

/** Runs the two unchanged extracted ChatActivity methods with the actual helper and a virtual UI queue. */
public final class AutoReadLifecycleTest {
    private static final long START = 10_000;
    private static final long OWNER = 1001;
    private static final long DID = 42;
    private static int checks;
    private static ExtractedChatAutoRead chat;
    private static MessagesController controller;
    private static TLRPC.TL_dialog dialog;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static int reads() {
        int total = 0;
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            total += MessagesController.getInstance(account).reads;
        }
        return total;
    }

    private static void baseline() {
        AndroidUtilities.testReset();
        SystemClock.testReset(START);
        Looper.ui = true;
        ApplicationLoader.applicationContext = new Context();
        ApplicationLoader.mainInterfacePaused = false;
        ApplicationLoader.isScreenOn = true;
        SharedConfig.appLocked = false;
        SharedConfig.isWaitingForPasscodeEnter = false;
        UserConfig.selectedAccount = 0;
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            UserConfig.getInstance(account).owner = OWNER + account;
            UserConfig.getInstance(account).active = true;
            MessagesController value = MessagesController.getInstance(account);
            value.users.clear();
            value.chats.clear();
            value.dialogs_dict.clear();
            value.reads = 0;
            value.beforeRead = null;
            AyuGhostController.getInstance(account).ghost = false;
            AyuGhostController.getInstance(account).sendRead = true;
        }
        AyuGhostPreferences.rules.clear();
        NaConfig.INSTANCE.getAutoRead().enabled = true;
        controller = MessagesController.getInstance(0);
        TLRPC.User user = new TLRPC.User();
        user.id = DID;
        controller.users.put(DID, user);
        dialog = new TLRPC.TL_dialog();
        dialog.id = DID;
        dialog.peer = new TLRPC.Peer();
        dialog.peer.user_id = DID;
        dialog.top_message = 345;
        dialog.last_message_date = 123;
        dialog.unread_count = 12;
        controller.dialogs_dict.put(DID, dialog);
        chat = new ExtractedChatAutoRead();
        chat.account = 0;
        chat.did = DID;
        chat.testSetOwner(OWNER);
        chat.testSetLoading(false);
        chat.testSetChatPaused(false);
        chat.testSetFragmentPaused(false);
        LaunchActivity.active = chat;
        LaunchActivity.top = chat;
        LaunchActivity.drawerOpen = false;
        controller.beforeRead = () -> check(chat.testAttempted(), "attempt consumed BEFORE actual read API");
    }

    private static void loadingDeadlineTests() {
        baseline();
        chat.testSetLoading(true);
        chat.testSchedule(); // First fully-visible/resumed callback, history still stalled.
        check(chat.testDeadline() == START + 2_500, "visibility anchors deadline despite firstLoading");
        check(AndroidUtilities.testPending() == 0 && !chat.testAttempted() && reads() == 0,
                "loading anchors only; it must not post a read runnable");
        AndroidUtilities.testAdvanceTo(START + 2_000);
        chat.testSchedule(); // Simulated onResume call to the same extracted scheduling method.
        check(chat.testDeadline() == START + 2_500 && AndroidUtilities.testPending() == 0,
                "resume while loading cannot reset deadline or start polling");
        AndroidUtilities.testAdvanceTo(START + 2_501);
        chat.testSetLoading(false);
        chat.testSchedule(); // Simulated messagesDidLoad call.
        check(chat.testDeadline() == START + 2_500 && AndroidUtilities.testPending() == 1,
                "late load keeps original expired deadline and posts one check");
        AndroidUtilities.testRunCurrent();
        check(chat.testAttempted() && reads() == 0 && dialog.unread_count == 12,
                "load after 2500ms consumes without reading intervening unread history");
        check(AndroidUtilities.testPending() == 0, "late-load expiry never requeues");
        chat.testSchedule();
        chat.testTry();
        check(reads() == 0 && AndroidUtilities.testPending() == 0, "expired late load is terminal");

        baseline();
        chat.testSetLoading(true);
        chat.testSchedule();
        AndroidUtilities.testAdvanceTo(START + 2_499);
        chat.testSetLoading(false);
        chat.testSchedule();
        AndroidUtilities.testRunCurrent();
        check(chat.testAttempted() && reads() == 1 && chat.testDeadline() == START + 2_500,
                "ready load at 2499ms can read exactly once before the original deadline");

        baseline();
        chat.testSetLoading(true);
        chat.testSchedule();
        AndroidUtilities.testAdvanceTo(START + 2_500);
        chat.testSetLoading(false);
        chat.testSchedule();
        AndroidUtilities.testRunCurrent();
        check(chat.testAttempted() && reads() == 0 && AndroidUtilities.testPending() == 0,
                "load at the exact deadline expires even when already ready");
    }

    private static void readinessRetryTests() {
        for (boolean missingCache : new boolean[]{false, true}) {
            baseline();
            if (missingCache) {
                controller.dialogs_dict.clear();
            } else {
                chat.view.focused = false;
            }
            chat.testSchedule();
            check(!chat.testAttempted() && AndroidUtilities.testPending() == 1 && reads() == 0,
                    "schedule posts rather than calling inline");
            AndroidUtilities.testRunCurrent();
            for (int step = 0; step <= 3; step++) {
                AndroidUtilities.testAdvanceTo(START + step * 100L);
                check(!chat.testAttempted() && reads() == 0 && AndroidUtilities.testPending() == 1,
                        "not-ready check leaves exactly one pending retry at step " + step);
                check(AndroidUtilities.testNextTime() == START + (step + 1) * 100L,
                        "retry is every 100ms, without backoff or busy loop");
            }
            chat.view.focused = true;
            controller.dialogs_dict.put(DID, dialog);
            // Reentrant lifecycle calls must see consumption before markDialogAsRead executes.
            controller.beforeRead = () -> {
                check(chat.testAttempted(), "single attempt consumed before a reentrant read callback");
                chat.testSchedule();
                chat.testTry();
            };
            AndroidUtilities.testAdvanceTo(START + 399);
            check(reads() == 0, "read waits for next scheduled retry, not readiness state mutation");
            AndroidUtilities.testAdvanceTo(START + 400);
            check(chat.testAttempted() && reads() == 1 && controller.lastMax == 345,
                    "readiness within window consumes and reads actual bounded top once");
            check(AndroidUtilities.testPending() == 0 && AndroidUtilities.postDelays.equals(List.of(0L, 100L, 100L, 100L, 100L)),
                    "ready attempt and reentrant calls schedule no further work");
            dialog.unread_count = 3;
            chat.testSchedule(); // Later loaded/resume callback.
            chat.testTry();
            check(reads() == 1 && dialog.unread_count == 3 && AndroidUtilities.testPending() == 0,
                    "new arrivals and later callbacks cannot turn one open into continuous reading");
        }
    }

    private static void callbackDeadlineAndExpiryTests() {
        baseline();
        chat.view.focused = false;
        chat.testSchedule();
        AndroidUtilities.testRunCurrent();
        AndroidUtilities.testAdvanceTo(START + 350);
        chat.testSchedule(); // onResume's invocation; no actual onResume body is extracted.
        check(chat.testDeadline() == START + 2_500 && AndroidUtilities.testPending() == 1
                        && AndroidUtilities.testNextTime() == START + 350,
                "resume keeps deadline and replaces pending retry, not duplicates it");
        AndroidUtilities.testRunCurrent();
        AndroidUtilities.testAdvanceTo(START + 800);
        chat.testSchedule(); // messagesDidLoad's invocation.
        check(chat.testDeadline() == START + 2_500 && AndroidUtilities.testPending() == 1,
                "loaded callback cannot restart initial-open readiness window");
        AndroidUtilities.testRunCurrent();
        AndroidUtilities.testAdvanceTo(START + 2_500);
        check(chat.testAttempted() && reads() == 0 && AndroidUtilities.testPending() == 0,
                "never-ready screen expires and stops all retries at original deadline");
        chat.view.focused = true;
        chat.testSchedule();
        chat.testTry();
        check(reads() == 0 && chat.testDeadline() == START + 2_500 && AndroidUtilities.testPending() == 0,
                "readiness after expiry does not reopen attempt");

        baseline();
        chat.view.focused = false;
        chat.testSchedule();
        AndroidUtilities.testAdvanceTo(START + 2_500);
        check(AndroidUtilities.executionTimes.size() == 26
                        && AndroidUtilities.executionTimes.get(0) == START
                        && AndroidUtilities.executionTimes.get(25) == START + 2_500,
                "uninterrupted wait checks at t=0,100,...,2500 and no later");
        check(AndroidUtilities.postDelays.get(0) == 0L
                        && AndroidUtilities.postDelays.subList(1, AndroidUtilities.postDelays.size()).stream()
                        .allMatch(delay -> delay == 100L),
                "all waiting retries use the production 100ms interval");
        check(chat.testAttempted() && reads() == 0 && AndroidUtilities.testPending() == 0,
                "expiry consumes without read or queued continuation");

        baseline();
        chat.testTry();
        check(chat.testAttempted() && chat.testDeadline() == 0 && reads() == 0,
                "stray runnable without initialized deadline fails closed");
    }

    private static void offscreenTests() {
        Map<String, Runnable> stops = new LinkedHashMap<>();
        stops.put("hidden", () -> chat.isFullyVisible = false);
        stops.put("BaseFragment paused", () -> chat.testSetFragmentPaused(true));
        stops.put("ChatActivity paused", () -> chat.testSetChatPaused(true));
        stops.put("finished", () -> chat.isFinished = true);
        for (Map.Entry<String, Runnable> stop : stops.entrySet()) {
            baseline();
            stop.getValue().run();
            chat.testSchedule();
            check(chat.testDeadline() == 0 && AndroidUtilities.testPending() == 0,
                    stop.getKey() + " cannot start deadline or schedule");
            baseline();
            chat.view.focused = false;
            chat.testSchedule();
            AndroidUtilities.testRunCurrent();
            stop.getValue().run();
            // A callback already in the queue must stop even without full lifecycle cancellation.
            AndroidUtilities.testAdvanceTo(START + 100);
            check(AndroidUtilities.testPending() == 0 && reads() == 0 && !chat.testAttempted(),
                    stop.getKey() + " pending check returns without ongoing polling or read");
            chat.testSchedule();
            AndroidUtilities.testAdvanceTo(START + 3_000);
            check(AndroidUtilities.testPending() == 0 && reads() == 0 && chat.testDeadline() == START + 2_500,
                    stop.getKey() + " remains quiet and never renews deadline");
        }
        baseline();
        chat.view.focused = false;
        chat.testSchedule();
        AndroidUtilities.testRunCurrent();
        chat.testSetLoading(true);
        AndroidUtilities.testAdvanceTo(START + 100);
        check(AndroidUtilities.testPending() == 0 && !chat.testAttempted() && reads() == 0,
                "return to firstLoading stops readiness retries without extending deadline");

        for (long resumeAt : new long[]{1_000, 2_501}) {
            baseline();
            chat.view.focused = false;
            chat.testSchedule();
            AndroidUtilities.testRunCurrent();
            chat.testSetFragmentPaused(true);
            chat.testSetChatPaused(true);
            chat.isFullyVisible = false;
            AndroidUtilities.testAdvanceTo(START + resumeAt);
            chat.testSetFragmentPaused(false);
            chat.testSetChatPaused(false);
            chat.isFullyVisible = true;
            chat.view.focused = true;
            chat.testSchedule(); // Resumed/visible again; never a new open.
            check(chat.testDeadline() == START + 2_500 && AndroidUtilities.testPending() == 1,
                    "resume after hidden/paused interval keeps original deadline");
            AndroidUtilities.testRunCurrent();
            check(chat.testAttempted() && reads() == (resumeAt < 2_500 ? 1 : 0)
                            && AndroidUtilities.testPending() == 0,
                    "resume only reads within original window, never after a long pause");
        }
    }

    private static void terminalReadyTests() {
        Map<String, Runnable> setup = new LinkedHashMap<>();
        setup.put("empty chat", () -> {
            dialog.top_message = 0;
            dialog.unread_count = 0;
        });
        setup.put("default off", () -> NaConfig.INSTANCE.getAutoRead().enabled = false);
        setup.put("never rule", () -> HihigramAutoRead.setDialogMode(0, OWNER, DID, HihigramAutoRead.MODE_NEVER));
        setup.put("ghost mode", () -> AyuGhostController.getInstance(0).ghost = true);
        setup.put("read packets disabled", () -> AyuGhostController.getInstance(0).sendRead = false);
        for (Map.Entry<String, Runnable> entry : setup.entrySet()) {
            baseline();
            entry.getValue().run();
            check(HihigramAutoRead.isReadyOnOpen(chat, OWNER), entry.getKey() + " is ready before authorization");
            chat.testSchedule();
            AndroidUtilities.testRunCurrent();
            check(chat.testAttempted() && reads() == 0 && AndroidUtilities.testPending() == 0,
                    entry.getKey() + " consumes one attempt with no read and no retry");
            check(AndroidUtilities.executionTimes.equals(List.of(START)), entry.getKey() + " ran once only");
            dialog.top_message = 350;
            dialog.unread_count = 2;
            AyuGhostController.getInstance(0).ghost = false;
            AyuGhostController.getInstance(0).sendRead = true;
            check(HihigramAutoRead.setDefaultEnabled(0, OWNER, true)
                            && HihigramAutoRead.setDialogMode(0, OWNER, DID, HihigramAutoRead.MODE_INHERIT),
                    "later settings changes can restore eligibility");
            AndroidUtilities.testAdvanceTo(START + 1_000);
            chat.testSchedule(); // messages-loaded or resumed, after settings changed.
            chat.testTry();
            check(reads() == 0 && dialog.unread_count == 2 && AndroidUtilities.testPending() == 0,
                    entry.getKey() + " later arrivals/settings/resume never reopen consumed attempt");
            check(chat.testDeadline() == START + 2_500, "consumed attempt keeps its original deadline");
        }
    }

    public static void main(String[] args) {
        loadingDeadlineTests();
        readinessRetryTests();
        callbackDeadlineAndExpiryTests();
        offscreenTests();
        terminalReadyTests();
        System.out.println("PASS: " + checks + " extracted ChatActivity lifecycle checks (real methods + helper).");
        System.out.println("Virtual clock/UI queue: first-visible loading deadline; 100ms readiness retry; "
                + "single consumption; no reset from resume/load; hidden/paused stop; strict 2500ms expiry.");
    }
}
