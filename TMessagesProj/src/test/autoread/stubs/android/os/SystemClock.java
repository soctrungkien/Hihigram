package android.os;

/** Explicit monotonic clock: no real time, sleeps, timers or background threads. */
public final class SystemClock {
    private static long elapsed;

    public static long elapsedRealtime() {
        return elapsed;
    }

    public static void testReset(long value) {
        elapsed = value;
    }

    public static void testAdvanceTo(long value) {
        if (value < elapsed) {
            throw new IllegalArgumentException("Test clock must not move backwards");
        }
        elapsed = value;
    }
}
