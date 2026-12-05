package xyz.nextalone.nagram.transfer;

import android.net.TrafficStats;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;

/** Current-process CPU/heaps/PSS and this application's Linux-UID traffic; never device-wide CPU. */
public final class AppPerformanceSampler {
    private static final long PSS_INTERVAL_MS = 5_000;
    private long previousAt = -1;
    private long previousCpu = -1;
    private long previousRx = -1;
    private long previousTx = -1;
    private long lastPssAt = -1;
    private long pssBytes = -1;

    /** Start a fresh interval on every screen resume; do not average in time spent off-screen. */
    public void reset() {
        previousAt = previousCpu = previousRx = previousTx = lastPssAt = -1;
        pssBytes = -1;
    }

    /** Call serially on a worker thread. Negative measurements mean unavailable/awaiting a baseline. */
    public Snapshot sample() {
        long now = SystemClock.elapsedRealtime();
        long cpu;
        long rx;
        long tx;
        try {
            cpu = Process.getElapsedCpuTime();
        } catch (RuntimeException | LinkageError ignored) {
            cpu = -1;
        }
        try {
            rx = TrafficStats.getUidRxBytes(Process.myUid());
        } catch (RuntimeException | LinkageError ignored) {
            rx = -1;
        }
        try {
            tx = TrafficStats.getUidTxBytes(Process.myUid());
        } catch (RuntimeException | LinkageError ignored) {
            tx = -1;
        }
        long elapsed = previousAt < 0 ? 0 : now - previousAt;
        double cpuPercent = deltaPerSecond(cpu, previousCpu, elapsed);
        if (cpuPercent >= 0) {
            // CPU counters are milliseconds: one fully busy core is 100%, not 1000 ms/s.
            cpuPercent /= 10.0;
        }
        double rxRate = deltaPerSecond(rx, previousRx, elapsed);
        double txRate = deltaPerSecond(tx, previousTx, elapsed);
        boolean cpuSupported = cpu >= 0;
        boolean rxSupported = rx >= 0;
        boolean txSupported = tx >= 0;
        previousAt = now;
        previousCpu = cpu;
        previousRx = rx;
        previousTx = tx;

        Runtime runtime = Runtime.getRuntime();
        long committed = runtime.totalMemory();
        long javaUsed = Math.max(0, committed - runtime.freeMemory());
        long javaLimit = runtime.maxMemory();
        long nativeUsed;
        try {
            nativeUsed = Debug.getNativeHeapAllocatedSize();
        } catch (RuntimeException | LinkageError ignored) {
            nativeUsed = -1;
        }
        if (lastPssAt < 0 || now - lastPssAt >= PSS_INTERVAL_MS) {
            lastPssAt = now;
            try {
                Debug.MemoryInfo info = new Debug.MemoryInfo();
                Debug.getMemoryInfo(info);
                int kibibytes = info.getTotalPss();
                pssBytes = kibibytes > 0 ? kibibytes * 1024L : -1;
            } catch (RuntimeException | LinkageError ignored) {
                pssBytes = -1;
            }
        }
        return new Snapshot(cpuPercent, cpuSupported, javaUsed, committed, javaLimit, nativeUsed, pssBytes,
                rxRate, rxSupported, txRate, txSupported);
    }

    private static double deltaPerSecond(long current, long previous, long elapsed) {
        if (current < 0 || previous < 0 || current < previous || elapsed <= 0) {
            return -1;
        }
        return (current - previous) * 1000.0 / elapsed;
    }

    public static final class Snapshot {
        /** CPU summed across app-process threads. A saturated core is 100%; may exceed 100%. */
        public final double appCpuPercent;
        public final boolean cpuSupported;
        public final long javaUsedBytes;
        public final long javaCommittedBytes;
        public final long javaLimitBytes;
        public final long nativeUsedBytes;
        public final long pssBytes;
        public final double rxBytesPerSecond;
        public final boolean rxSupported;
        public final double txBytesPerSecond;
        public final boolean txSupported;

        Snapshot(double appCpuPercent, boolean cpuSupported, long javaUsedBytes, long javaCommittedBytes,
                 long javaLimitBytes, long nativeUsedBytes, long pssBytes, double rxBytesPerSecond,
                 boolean rxSupported, double txBytesPerSecond, boolean txSupported) {
            this.appCpuPercent = appCpuPercent;
            this.cpuSupported = cpuSupported;
            this.javaUsedBytes = javaUsedBytes;
            this.javaCommittedBytes = javaCommittedBytes;
            this.javaLimitBytes = javaLimitBytes;
            this.nativeUsedBytes = nativeUsedBytes;
            this.pssBytes = pssBytes;
            this.rxBytesPerSecond = rxBytesPerSecond;
            this.rxSupported = rxSupported;
            this.txBytesPerSecond = txBytesPerSecond;
            this.txSupported = txSupported;
        }
    }
}
