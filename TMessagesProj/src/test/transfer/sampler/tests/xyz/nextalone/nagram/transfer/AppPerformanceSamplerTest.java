package xyz.nextalone.nagram.transfer;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import android.os.Debug;
import android.os.SystemClock;
import android.net.TrafficStats;

public class AppPerformanceSamplerTest {
    private AppPerformanceSampler sampler;
    @Before public void before() {
        SystemClock.now = 1000;
        android.os.Process.cpu = 100;
        android.os.Process.fail = false;
        TrafficStats.rx = 1000; TrafficStats.tx = 2000;
        TrafficStats.failRx = TrafficStats.failTx = false;
        TrafficStats.rxUid = TrafficStats.txUid = 0;
        Debug.nativeBytes = 4096; Debug.pssKiB = 2048; Debug.memoryReads = 0;
        Debug.failNative = Debug.failPss = false;
        sampler = new AppPerformanceSampler();
    }
    @Test public void firstSampleIsABaselineNotAFabricatedZero() {
        AppPerformanceSampler.Snapshot s = sampler.sample();
        assertTrue(s.cpuSupported); assertTrue(s.rxSupported); assertTrue(s.txSupported);
        assertEquals(-1, s.appCpuPercent, 0);
        assertEquals(-1, s.rxBytesPerSecond, 0);
        assertEquals(-1, s.txBytesPerSecond, 0);
    }
    @Test public void computesCpuAndUidBytesPerSecondUsingElapsedTime() {
        sampler.sample();
        SystemClock.now += 2000;
        android.os.Process.cpu += 3000;
        TrafficStats.rx += 2048; TrafficStats.tx += 4096;
        AppPerformanceSampler.Snapshot s = sampler.sample();
        assertEquals(150, s.appCpuPercent, 0);
        assertEquals(1024, s.rxBytesPerSecond, 0);
        assertEquals(2048, s.txBytesPerSecond, 0);
        assertEquals(android.os.Process.myUid(), TrafficStats.rxUid);
        assertEquals(android.os.Process.myUid(), TrafficStats.txUid);
    }
    @Test public void identicalCountersAreRealMeasuredZeroes() {
        sampler.sample(); SystemClock.now += 1000;
        AppPerformanceSampler.Snapshot s = sampler.sample();
        assertEquals(0, s.appCpuPercent, 0);
        assertEquals(0, s.rxBytesPerSecond, 0);
        assertEquals(0, s.txBytesPerSecond, 0);
    }
    @Test public void unsupportedAndExceptionsAreSeparateFromBaselines() {
        android.os.Process.fail = true;
        TrafficStats.rx = -1; TrafficStats.failTx = true;
        Debug.failNative = Debug.failPss = true;
        AppPerformanceSampler.Snapshot s = sampler.sample();
        assertFalse(s.cpuSupported); assertFalse(s.rxSupported); assertFalse(s.txSupported);
        assertEquals(-1, s.appCpuPercent, 0);
        assertEquals(-1, s.nativeUsedBytes); assertEquals(-1, s.pssBytes);
    }
    @Test public void receiveAndTransmitAvailabilityAreIndependent() {
        TrafficStats.failRx = true;
        sampler.sample(); SystemClock.now += 1000; TrafficStats.tx += 900;
        AppPerformanceSampler.Snapshot s = sampler.sample();
        assertFalse(s.rxSupported); assertTrue(s.txSupported);
        assertEquals(900, s.txBytesPerSecond, 0);
    }
    @Test public void counterResetsDoNotProduceNegativeTraffic() {
        sampler.sample(); SystemClock.now += 1000;
        android.os.Process.cpu = 5; TrafficStats.rx = 10; TrafficStats.tx = 20;
        AppPerformanceSampler.Snapshot reset = sampler.sample();
        assertEquals(-1, reset.appCpuPercent, 0);
        assertEquals(-1, reset.rxBytesPerSecond, 0);
        SystemClock.now += 1000;
        android.os.Process.cpu += 500; TrafficStats.rx += 1024;
        assertEquals(50, sampler.sample().appCpuPercent, 0);
    }
    @Test public void zeroOrBackwardsTimeReestablishesTheBaseline() {
        sampler.sample();
        android.os.Process.cpu += 100;
        assertEquals(-1, sampler.sample().appCpuPercent, 0);
        SystemClock.now -= 500;
        assertEquals(-1, sampler.sample().rxBytesPerSecond, 0);
        SystemClock.now += 1000;
        android.os.Process.cpu += 500;
        assertEquals(50, sampler.sample().appCpuPercent, 0);
    }
    @Test public void resumeResetDoesNotAverageAcrossTimeSpentPaused() {
        sampler.sample(); SystemClock.now += 600_000;
        android.os.Process.cpu += 500_000;
        sampler.reset();
        AppPerformanceSampler.Snapshot s = sampler.sample();
        assertEquals(-1, s.appCpuPercent, 0); assertEquals(-1, s.txBytesPerSecond, 0);
        assertEquals(2, Debug.memoryReads);
    }
    @Test public void pssUsesKibibytesAndIsSampledAtMostEveryFiveSeconds() {
        assertEquals(2048 * 1024L, sampler.sample().pssBytes);
        Debug.pssKiB = 8192;
        for (int i = 0; i < 4; i++) {
            SystemClock.now += 1000;
            assertEquals(2048 * 1024L, sampler.sample().pssBytes);
        }
        assertEquals(1, Debug.memoryReads);
        SystemClock.now += 1000;
        assertEquals(8192 * 1024L, sampler.sample().pssBytes);
        assertEquals(2, Debug.memoryReads);
    }
    @Test public void zeroPssIsUnavailableNotZeroMemory() {
        Debug.pssKiB = 0;
        assertEquals(-1, sampler.sample().pssBytes);
    }
    @Test public void javaAndNativeMemoryUseRealByteCounters() {
        AppPerformanceSampler.Snapshot s = sampler.sample();
        assertTrue(s.javaUsedBytes >= 0);
        assertTrue(s.javaCommittedBytes >= s.javaUsedBytes);
        assertTrue(s.javaLimitBytes >= s.javaCommittedBytes);
        assertEquals(4096, s.nativeUsedBytes);
    }
    @Test public void largeSupportedByteCountersDoNotOverflow() {
        TrafficStats.rx = Long.MAX_VALUE - 2000;
        sampler.sample(); SystemClock.now += 1000;
        TrafficStats.rx = Long.MAX_VALUE - 1000;
        assertEquals(1000, sampler.sample().rxBytesPerSecond, 0);
    }
}
