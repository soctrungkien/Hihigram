package com.exteragram.messenger.plugins.xposed;

import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.lang.reflect.Constructor;
import java.lang.reflect.Member;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Per-hook profiler for plugin Xposed hooks.
 *
 * <p>One instance belongs to one hook callback (a before/after side of a
 * {@code PyMethodHook}, or a {@code PyMethodReplacement}). The hot path does not allocate:
 *
 * <pre>
 * stats.setTarget(param.method);
 * long start = stats.begin();
 * try {
 *     ...
 * } finally {
 *     stats.end(start);
 * }
 * </pre>
 *
 * <p>When profiling is disabled {@link #begin()} returns {@link #NO_START} and
 * {@link #end(long)} does nothing. Counters are LongAdder/AtomicLong, so hook threads do
 * not contend on a lock. Instances register themselves weakly: while the hook is alive its
 * stats are alive, and dropping the hook lets both be collected.
 */
public final class HookStats {

    /** Token returned by {@link #begin()} while profiling is disabled. */
    public static final long NO_START = 0L;

    private static final Set<HookStats> ALL = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<HookStats, Boolean>()));
    private static volatile boolean enabled;

    /** Optional source of blocker names (e.g. another plugin running on another thread). */
    private static volatile BlockerProvider blockerProvider;

    private final String pluginId;
    private final String side;
    private final Set<Member> seenTargets = ConcurrentHashMap.newKeySet();
    private final AtomicInteger targetCount = new AtomicInteger();
    private volatile String target = "?";
    private volatile int number = HookNumbers.NONE;

    private final LongAdder calls = new LongAdder();
    private final LongAdder totalNs = new LongAdder();
    private final AtomicLong maxNs = new AtomicLong();
    private final LongAdder mainCalls = new LongAdder();
    private final LongAdder mainNs = new LongAdder();
    private final AtomicLong mainMaxNs = new AtomicLong();
    private final LongAdder blockedCalls = new LongAdder();
    private final LongAdder blockedNs = new LongAdder();
    private final ConcurrentHashMap<String, LongAdder> blockers = new ConcurrentHashMap<>();

    /**
     * @param pluginId owning plugin
     * @param side     short label such as {@code before}, {@code after} or {@code replace}
     */
    public HookStats(String pluginId, String side) {
        this.pluginId = pluginId == null ? "?" : pluginId;
        this.side = side == null ? "" : side;
        ALL.add(this);
    }

    public static HookStats of(String pluginId, String side) {
        return new HookStats(pluginId, side);
    }

    // ---------- targets and ids ----------

    /**
     * Attach the hooked member. Safe to call on every invocation: repeated calls with the
     * same member are ignored, so the target count only grows for genuinely new targets.
     */
    public void setTarget(Member member) {
        if (member == null || !seenTargets.add(member)) {
            return;
        }
        final Class<?> declaring = member.getDeclaringClass();
        final String className = declaring == null ? "?" : declaring.getName();
        final String name = className.substring(className.lastIndexOf('.') + 1) + '.'
                + (member instanceof Constructor ? "<init>" : member.getName());
        final int count = targetCount.incrementAndGet();
        target = count == 1 ? name : name + " x" + count;
        if (count == 1) {
            number = HookNumbers.of(pluginId, name);
        }
    }

    public String getPluginId() {
        return pluginId;
    }

    public String getSide() {
        return side;
    }

    public String getTarget() {
        return target;
    }

    /** Stable {@link HookNumbers} id, or {@link HookNumbers#NONE} before a target is known. */
    public int getNumber() {
        return number;
    }

    public String getTag() {
        return HookNumbers.tag(number);
    }

    // ---------- enable / disable ----------

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static void enable() {
        enabled = true;
    }

    public static void disable() {
        enabled = false;
    }

    /** Reset every counter and start collecting. */
    public static void start() {
        resetAll();
        enabled = true;
    }

    public static void stop() {
        enabled = false;
    }

    public static void setBlockerProvider(BlockerProvider provider) {
        blockerProvider = provider;
    }

    public interface BlockerProvider {
        /** Name of whatever blocks the current thread, or {@code null}. */
        String blockerForCurrentThread();
    }

    private static String currentBlocker() {
        final BlockerProvider provider = blockerProvider;
        if (provider == null) {
            return null;
        }
        try {
            return provider.blockerForCurrentThread();
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ---------- hot path ----------

    /**
     * Start a measurement. Returns a token for {@link #end(long)}; it is
     * {@link #NO_START} while profiling is disabled, in which case {@code end} is a no-op.
     */
    public long begin() {
        if (!enabled) {
            return NO_START;
        }
        final long now = System.nanoTime();
        // 0 is reserved for "disabled"; a real sample exactly at nanoTime 0 is nudged by 1ns.
        return now == NO_START ? 1L : now;
    }

    public void end(long startNs) {
        end(startNs, currentBlocker());
    }

    public void end(long startNs, String blocker) {
        if (startNs == NO_START || !enabled) {
            return;
        }
        long elapsed = System.nanoTime() - startNs;
        if (elapsed < 0L) {
            elapsed = 0L;
        }
        record(elapsed, blocker);
    }

    /** Null-safe helpers for call sites that may not have a stats instance. */
    public static long begin(HookStats stats) {
        return stats == null ? NO_START : stats.begin();
    }

    public static void end(HookStats stats, long startNs) {
        if (stats != null) {
            stats.end(startNs);
        }
    }

    public static void end(HookStats stats, long startNs, String blocker) {
        if (stats != null) {
            stats.end(startNs, blocker);
        }
    }

    /** Record an already measured duration. */
    public void record(long elapsedNs, String blocker) {
        if (!enabled) {
            return;
        }
        final boolean main = isMainThread();
        calls.increment();
        totalNs.add(elapsedNs);
        updateMax(maxNs, elapsedNs);
        if (main) {
            mainCalls.increment();
            mainNs.add(elapsedNs);
            updateMax(mainMaxNs, elapsedNs);
        }
        if (blocker != null) {
            blockedCalls.increment();
            blockedNs.add(elapsedNs);
            blockers.computeIfAbsent(blocker, ignored -> new LongAdder()).increment();
        }
    }

    public static boolean isMainThread() {
        final Looper main = Looper.getMainLooper();
        return main != null && Looper.myLooper() == main;
    }

    private static void updateMax(AtomicLong max, long value) {
        long current;
        while (value > (current = max.get()) && !max.compareAndSet(current, value)) {
            // retry
        }
    }

    // ---------- counters ----------

    public long getCalls() {
        return calls.sum();
    }

    public long getTotalNs() {
        return totalNs.sum();
    }

    public long getMaxNs() {
        return maxNs.get();
    }

    public long getMainCalls() {
        return mainCalls.sum();
    }

    public long getMainNs() {
        return mainNs.sum();
    }

    public long getMainMaxNs() {
        return mainMaxNs.get();
    }

    public long getBlockedCalls() {
        return blockedCalls.sum();
    }

    public long getBlockedNs() {
        return blockedNs.sum();
    }

    /** Snapshot of blocker name to hit count. */
    public Map<String, Long> getBlockers() {
        final Map<String, Long> out = new LinkedHashMap<>();
        for (Map.Entry<String, LongAdder> entry : blockers.entrySet()) {
            out.put(entry.getKey(), entry.getValue().sum());
        }
        return out;
    }

    // ---------- reset ----------

    public void reset() {
        calls.reset();
        totalNs.reset();
        maxNs.set(0L);
        mainCalls.reset();
        mainNs.reset();
        mainMaxNs.set(0L);
        blockedCalls.reset();
        blockedNs.reset();
        blockers.clear();
    }

    public static void resetAll() {
        for (HookStats stats : snapshot()) {
            stats.reset();
        }
    }

    private static ArrayList<HookStats> snapshot() {
        synchronized (ALL) {
            return new ArrayList<>(ALL);
        }
    }

    // ---------- export ----------

    public JSONObject toJson() {
        final JSONObject out = new JSONObject();
        final long callCount = calls.sum();
        final long total = totalNs.sum();
        try {
            out.put("number", number);
            out.put("tag", HookNumbers.tag(number));
            out.put("plugin", pluginId);
            out.put("side", side);
            out.put("target", target);
            out.put("calls", callCount);
            out.put("totalNs", total);
            out.put("avgNs", callCount == 0 ? 0 : total / callCount);
            out.put("maxNs", maxNs.get());
            out.put("mainCalls", mainCalls.sum());
            out.put("mainNs", mainNs.sum());
            out.put("mainMaxNs", mainMaxNs.get());
            out.put("blockedCalls", blockedCalls.sum());
            out.put("blockedNs", blockedNs.sum());
            final JSONObject blocked = new JSONObject();
            for (Map.Entry<String, LongAdder> entry : blockers.entrySet()) {
                blocked.put(entry.getKey(), entry.getValue().sum());
            }
            out.put("blockers", blocked);
        } catch (JSONException ignored) {
            // Keys are constants and values are primitives; nothing here can actually fail.
        }
        return out;
    }

    /** All registered hooks, ordered by numeric id for stable UI output. */
    public static JSONArray exportJson() {
        final ArrayList<HookStats> list = snapshot();
        list.sort((a, b) -> Integer.compare(a.getNumber(), b.getNumber()));
        final JSONArray out = new JSONArray();
        for (HookStats stats : list) {
            out.put(stats.toJson());
        }
        return out;
    }

    public static String exportJsonString() {
        return exportJson().toString();
    }

    /** Compact text table, adapted from the upstream profiler report. */
    public static void appendReport(StringBuilder out) {
        out.append("\n== plugin hooks ==\n");
        final ArrayList<HookStats> active = new ArrayList<>();
        for (HookStats stats : snapshot()) {
            if (stats.calls.sum() > 0) {
                active.add(stats);
            }
        }
        if (active.isEmpty()) {
            out.append("no plugin hook calls\n");
            return;
        }
        active.sort((a, b) -> {
            final int byMain = Long.compare(b.mainNs.sum(), a.mainNs.sum());
            return byMain != 0 ? byMain : Long.compare(b.totalNs.sum(), a.totalNs.sum());
        });
        out.append("     #  calls  total ms    avg us   max ms  main calls   main ms  main max  blocked  hook\n");
        for (HookStats stats : active) {
            final long callCount = stats.calls.sum();
            final long total = stats.totalNs.sum();
            out.append(String.format(Locale.US,
                    "%6s %6d %9.1f %9.1f %8.2f %11d %9.1f %9.2f %8d  %s %s %s\n",
                    HookNumbers.tag(stats.number), callCount, total / 1e6, total / 1e3 / callCount,
                    stats.maxNs.get() / 1e6, stats.mainCalls.sum(), stats.mainNs.sum() / 1e6,
                    stats.mainMaxNs.get() / 1e6, stats.blockedCalls.sum(),
                    stats.pluginId, stats.side, stats.target));
            if (!stats.blockers.isEmpty()) {
                out.append("            waited on:");
                for (Map.Entry<String, LongAdder> entry : stats.blockers.entrySet()) {
                    out.append(' ').append(entry.getKey()).append('=').append(entry.getValue().sum());
                }
                out.append('\n');
            }
        }
    }

    public static String report() {
        final StringBuilder out = new StringBuilder();
        appendReport(out);
        return out.toString();
    }

    @Override
    public String toString() {
        return getTag() + ' ' + pluginId + ' ' + side + ' ' + target + " calls=" + calls.sum();
    }
}
