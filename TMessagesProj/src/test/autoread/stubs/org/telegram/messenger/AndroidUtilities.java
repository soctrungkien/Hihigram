package org.telegram.messenger;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/** Deterministic UI queue: zero delay is posted (not inline), matching the real API's Handler use. */
public final class AndroidUtilities {
    private record Posted(long time, long order, Runnable runnable) { }
    private static final PriorityQueue<Posted> QUEUE = new PriorityQueue<>(
            Comparator.comparingLong(Posted::time).thenComparingLong(Posted::order));
    private static long order;
    public static final List<Long> postDelays = new ArrayList<>();
    public static final List<Long> executionTimes = new ArrayList<>();
    public static int cancellations;

    public static void runOnUIThread(Runnable runnable) {
        runOnUIThread(runnable, 0);
    }

    public static void runOnUIThread(Runnable runnable, long delay) {
        if (delay < 0) {
            throw new IllegalArgumentException("Unexpected negative delay");
        }
        postDelays.add(delay);
        QUEUE.add(new Posted(SystemClock.elapsedRealtime() + delay, order++, runnable));
    }

    public static void cancelRunOnUIThread(Runnable runnable) {
        cancellations++;
        QUEUE.removeIf(posted -> posted.runnable() == runnable);
    }

    public static void testReset() {
        QUEUE.clear();
        postDelays.clear();
        executionTimes.clear();
        cancellations = 0;
        order = 0;
    }

    public static int testPending() {
        return QUEUE.size();
    }

    public static long testNextTime() {
        return QUEUE.isEmpty() ? -1 : QUEUE.peek().time();
    }

    public static void testRunCurrent() {
        testAdvanceTo(SystemClock.elapsedRealtime());
    }

    public static void testAdvanceTo(long target) {
        if (target < SystemClock.elapsedRealtime()) {
            throw new IllegalArgumentException("Cannot dispatch backwards in time");
        }
        int count = 0;
        while (!QUEUE.isEmpty() && QUEUE.peek().time() <= target) {
            if (++count > 1_000) {
                throw new AssertionError("Unbounded UI work in one clock advance");
            }
            Posted posted = QUEUE.remove();
            SystemClock.testAdvanceTo(Math.max(SystemClock.elapsedRealtime(), posted.time()));
            executionTimes.add(SystemClock.elapsedRealtime());
            posted.runnable().run();
        }
        SystemClock.testAdvanceTo(target);
    }
}
