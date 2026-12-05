package xyz.nextalone.nagram.transfer;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * UI-thread progress model. Times are monotonic milliseconds, supplied by the caller.
 * Each (account, file) has one cumulative-byte baseline; duplicate notifications add no bytes.
 * The first report (including bytes restored from a partial file) is deliberately not throughput.
 */
public final class DownloadProgressTracker {
    public static final long STALE_AFTER_MS = 15_000;
    private static final long RATE_WINDOW_MS = 3_000;
    private static final long MIN_SAMPLE_MS = 250;
    private static final int MAX_TRANSFERS = 512;

    private final HashMap<String, Transfer> transfers = new HashMap<>();
    // Keep a bounded last baseline for stale files. A duplicate must not resurrect an idle ticker.
    private final LinkedHashMap<String, Long> staleBaselines = new LinkedHashMap<>();

    public void onProgress(int account, String file, long downloaded, long total, long now) {
        if (file == null || file.isEmpty() || downloaded < 0) {
            return;
        }
        prune(now);
        String key = key(account, file);
        if (total > 0 && downloaded >= total) {
            transfers.remove(key);
            staleBaselines.remove(key);
            return;
        }
        Transfer transfer = transfers.get(key);
        if (transfer == null) {
            Long staleBaseline = staleBaselines.get(key);
            if (staleBaseline != null && downloaded == staleBaseline) {
                return;
            }
            staleBaselines.remove(key);
            if (transfers.size() >= MAX_TRANSFERS) {
                removeOldest();
            }
            transfers.put(key, new Transfer(downloaded, total, now));
            return;
        }
        if (downloaded < transfer.downloaded) {
            // A retry/restart has a new baseline, not negative traffic or a huge catch-up spike.
            transfers.put(key, new Transfer(downloaded, total, now));
            return;
        }
        long delta = downloaded - transfer.downloaded;
        if (delta > 0) {
            while (!transfer.changes.isEmpty() && transfer.changes.peekFirst().at <= now - RATE_WINDOW_MS) {
                transfer.changes.removeFirst();
            }
            transfer.changes.addLast(new ByteChange(now, delta));
            transfer.lastAdvanceAt = now;
            transfer.measured = true;
        }
        transfer.downloaded = downloaded;
        transfer.total = total;
    }

    public void onFinished(int account, String file) {
        if (file != null) {
            String key = key(account, file);
            transfers.remove(key);
            staleBaselines.remove(key);
        }
    }

    public Snapshot snapshot(long now) {
        prune(now);
        double bytesPerSecond = 0;
        double remainingBytes = 0;
        boolean anyMeasured = false;
        boolean etaMeasurable = !transfers.isEmpty();
        for (Transfer transfer : transfers.values()) {
            long cutoff = now - RATE_WINDOW_MS;
            while (!transfer.changes.isEmpty() && transfer.changes.peekFirst().at <= cutoff) {
                transfer.changes.removeFirst();
            }
            long elapsed = Math.min(RATE_WINDOW_MS, Math.max(0, now - transfer.startedAt));
            double bytes = 0;
            for (ByteChange change : transfer.changes) {
                bytes += change.bytes;
            }
            double rate = elapsed >= MIN_SAMPLE_MS ? bytes * 1000.0 / elapsed : 0;
            boolean measured = transfer.measured && elapsed >= MIN_SAMPLE_MS;
            anyMeasured |= measured;
            bytesPerSecond += rate;
            if (!measured || rate <= 0 || transfer.total <= transfer.downloaded) {
                etaMeasurable = false;
            } else {
                remainingBytes += transfer.total - transfer.downloaded;
            }
        }
        long eta = -1;
        if (etaMeasurable && bytesPerSecond > 0) {
            double seconds = Math.ceil(remainingBytes / bytesPerSecond);
            if (seconds < Long.MAX_VALUE) {
                eta = Math.max(1, (long) seconds);
            }
        }
        return new Snapshot(transfers.size(), anyMeasured ? bytesPerSecond : -1, eta);
    }

    public void clear() {
        transfers.clear();
        staleBaselines.clear();
    }

    private void prune(long now) {
        Iterator<Map.Entry<String, Transfer>> iterator = transfers.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Transfer> entry = iterator.next();
            Transfer transfer = entry.getValue();
            // Repeated reports of the same value must not keep a dead download alive.
            if (now < transfer.startedAt || now - transfer.lastAdvanceAt >= STALE_AFTER_MS) {
                rememberStale(entry.getKey(), transfer.downloaded);
                iterator.remove();
            }
        }
    }

    private void rememberStale(String key, long downloaded) {
        staleBaselines.remove(key);
        staleBaselines.put(key, downloaded);
        if (staleBaselines.size() > MAX_TRANSFERS) {
            staleBaselines.remove(staleBaselines.keySet().iterator().next());
        }
    }

    private void removeOldest() {
        String oldestKey = null;
        long oldestTime = Long.MAX_VALUE;
        for (Map.Entry<String, Transfer> entry : transfers.entrySet()) {
            if (entry.getValue().lastAdvanceAt < oldestTime) {
                oldestTime = entry.getValue().lastAdvanceAt;
                oldestKey = entry.getKey();
            }
        }
        if (oldestKey != null) {
            rememberStale(oldestKey, transfers.remove(oldestKey).downloaded);
        }
    }

    private static String key(int account, String file) {
        return account + ":" + file;
    }

    private static final class Transfer {
        final long startedAt;
        final ArrayDeque<ByteChange> changes = new ArrayDeque<>();
        long lastAdvanceAt;
        long downloaded;
        long total;
        boolean measured;

        Transfer(long downloaded, long total, long now) {
            this.downloaded = downloaded;
            this.total = total;
            startedAt = lastAdvanceAt = now;
        }
    }

    private static final class ByteChange {
        final long at;
        final long bytes;

        ByteChange(long at, long bytes) {
            this.at = at;
            this.bytes = bytes;
        }
    }

    public static final class Snapshot {
        /** Downloads observed making progress recently, not queued items or HTTP connections. */
        public final int activeCount;
        /** Payload bytes/second; -1 until at least two advancing progress reports are available. */
        public final double bytesPerSecond;
        /** Aggregate estimate, or -1 if any active download has an unknown size/rate. */
        public final long etaSeconds;

        Snapshot(int activeCount, double bytesPerSecond, long etaSeconds) {
            this.activeCount = activeCount;
            this.bytesPerSecond = bytesPerSecond;
            this.etaSeconds = etaSeconds;
        }
    }
}
