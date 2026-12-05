package xyz.nextalone.nagram.transfer;

import org.junit.Test;
import java.util.Locale;
import static org.junit.Assert.*;

public class DownloadProgressTrackerTest {
    private final DownloadProgressTracker tracker = new DownloadProgressTracker();

    @Test public void firstCumulativeSampleIsOnlyABaseline() {
        tracker.onProgress(0, "resumed", 4_000_000, 9_000_000, 0);
        assertEquals(1, tracker.snapshot(0).activeCount);
        assertEquals(-1, tracker.snapshot(0).bytesPerSecond, 0);
        assertEquals(-1, tracker.snapshot(0).etaSeconds);
        tracker.onProgress(0, "resumed", 4_001_000, 9_000_000, 1000);
        assertEquals(1000, tracker.snapshot(1000).bytesPerSecond, 0);
    }

    @Test public void duplicateProgressNeverAddsBytes() {
        tracker.onProgress(0, "a", 100, 10_000, 0);
        tracker.onProgress(0, "a", 1100, 10_000, 1000);
        tracker.onProgress(0, "a", 1100, 10_000, 1000);
        tracker.onProgress(0, "a", 1100, 10_000, 1000);
        assertEquals(1, tracker.snapshot(1000).activeCount);
        assertEquals(1000, tracker.snapshot(1000).bytesPerSecond, 0);
        assertEquals(9, tracker.snapshot(1000).etaSeconds);
    }

    @Test public void sameFileOnDifferentAccountsIsCountedIndependently() {
        tracker.onProgress(0, "same", 0, 10_000, 0);
        tracker.onProgress(1, "same", 0, 10_000, 0);
        tracker.onProgress(0, "same", 1000, 10_000, 1000);
        tracker.onProgress(1, "same", 2000, 10_000, 1000);
        assertEquals(2, tracker.snapshot(1000).activeCount);
        assertEquals(3000, tracker.snapshot(1000).bytesPerSecond, 0);
        assertEquals(6, tracker.snapshot(1000).etaSeconds);
        tracker.onFinished(0, "same");
        assertEquals(1, tracker.snapshot(1000).activeCount);
        assertEquals(2000, tracker.snapshot(1000).bytesPerSecond, 0);
    }

    @Test public void unknownSizesDoNotPretendToHaveAnEta() {
        tracker.onProgress(0, "unknown", 0, 0, 0);
        tracker.onProgress(0, "unknown", 1000, 0, 1000);
        assertEquals(1000, tracker.snapshot(1000).bytesPerSecond, 0);
        assertEquals(-1, tracker.snapshot(1000).etaSeconds);
    }

    @Test public void finalProgressAndFailureRemoveTheFile() {
        tracker.onProgress(0, "a", 0, 1000, 0);
        tracker.onProgress(0, "a", 1000, 1000, 1000);
        assertEquals(0, tracker.snapshot(1000).activeCount);
        tracker.onProgress(0, "b", 0, 1000, 1000);
        tracker.onFinished(0, "b");
        tracker.onFinished(0, "b");
        assertEquals(0, tracker.snapshot(1000).activeCount);
    }

    @Test public void stallsDecayToZeroThenExpire() {
        tracker.onProgress(0, "a", 0, 10_000, 0);
        tracker.onProgress(0, "a", 1000, 10_000, 1000);
        assertEquals(0, tracker.snapshot(4000).bytesPerSecond, 0);
        assertEquals(-1, tracker.snapshot(4000).etaSeconds);
        assertEquals(1, tracker.snapshot(15_999).activeCount);
        assertEquals(0, tracker.snapshot(16_000).activeCount);
    }

    @Test public void duplicateReportsCannotResurrectStaleTransfers() {
        tracker.onProgress(0, "a", 1000, 10_000, 0);
        for (int time = 1000; time <= 60_000; time += 1000) {
            tracker.onProgress(0, "a", 1000, 10_000, time);
            if (time >= 15_000) {
                assertEquals(0, tracker.snapshot(time).activeCount);
            }
        }
        tracker.onProgress(0, "a", 1500, 10_000, 61_000);
        assertEquals(1, tracker.snapshot(61_000).activeCount);
        assertEquals(-1, tracker.snapshot(61_000).bytesPerSecond, 0);
        tracker.onProgress(0, "a", 2500, 10_000, 62_000);
        assertEquals(1000, tracker.snapshot(62_000).bytesPerSecond, 0);
    }

    @Test public void restartEstablishesANewBaseline() {
        tracker.onProgress(0, "a", 5000, 10_000, 0);
        tracker.onProgress(0, "a", 6000, 10_000, 1000);
        tracker.onProgress(0, "a", 0, 10_000, 2000);
        assertEquals(-1, tracker.snapshot(2000).bytesPerSecond, 0);
        tracker.onProgress(0, "a", 500, 10_000, 3000);
        assertEquals(500, tracker.snapshot(3000).bytesPerSecond, 0);
    }

    @Test public void veryShortIntervalsCannotShowAnEta() {
        tracker.onProgress(0, "a", 0, 10_000, 0);
        tracker.onProgress(0, "a", 1000, 10_000, 1);
        assertEquals(-1, tracker.snapshot(1).bytesPerSecond, 0);
        assertEquals(-1, tracker.snapshot(1).etaSeconds);
    }

    @Test public void slidingWindowDoesNotRetainOldTraffic() {
        tracker.onProgress(0, "a", 0, 20_000, 0);
        for (int time = 1000; time <= 10_000; time += 1000) {
            tracker.onProgress(0, "a", time, 20_000, time);
            assertEquals(1000, tracker.snapshot(time).bytesPerSecond, 0);
        }
        assertEquals(10, tracker.snapshot(10_000).etaSeconds);
    }

    @Test public void malformedProgressIsIgnoredAndModelIsBounded() {
        tracker.onProgress(0, null, 0, 0, 0);
        tracker.onProgress(0, "", 0, 0, 0);
        tracker.onProgress(0, "negative", -1, 1000, 0);
        assertEquals(0, tracker.snapshot(0).activeCount);
        for (int i = 0; i < 2000; i++) {
            tracker.onProgress(0, "file" + i, 1, 10_000, 0);
        }
        assertEquals(512, tracker.snapshot(0).activeCount);
        tracker.clear();
        assertEquals(0, tracker.snapshot(0).activeCount);
    }

    @Test public void longByteCountersDoNotOverflowToNegativeSpeed() {
        tracker.onProgress(0, "a", Long.MAX_VALUE - 2000, Long.MAX_VALUE, 0);
        tracker.onProgress(0, "a", Long.MAX_VALUE - 1000, Long.MAX_VALUE, 1000);
        assertEquals(1000, tracker.snapshot(1000).bytesPerSecond, 0);
        assertEquals(1, tracker.snapshot(1000).etaSeconds);
    }

    @Test public void explicitIecUnitsAndBytePerSecondAreUnambiguous() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.US);
            assertEquals("1 KiB", TransferFormat.bytes(1024));
            assertEquals("1 MiB", TransferFormat.bytes(1024 * 1024));
            assertEquals("1.5 MiB", TransferFormat.bytes(1.5 * 1024 * 1024));
            assertEquals("1 KiB/s", TransferFormat.rate(1024));
            assertEquals("0 B/s", TransferFormat.rate(0));
            assertEquals("125%", TransferFormat.percent(125));
        } finally {
            Locale.setDefault(original);
        }
    }
}
