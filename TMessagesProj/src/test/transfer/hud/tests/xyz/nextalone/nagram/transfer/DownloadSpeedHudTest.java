package xyz.nextalone.nagram.transfer;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import static org.junit.Assert.*;
import android.app.Activity;
import android.view.View;
import android.widget.*;
import android.os.Looper;
import android.os.SystemClock;
import java.util.Locale;
import org.telegram.messenger.*;
import xyz.nextalone.nagram.NaConfig;

public class DownloadSpeedHudTest {
private FrameLayout root;
private DownloadSpeedHud hud;
private TextView label;
private Locale oldLocale;
@Before public void before() {
oldLocale = Locale.getDefault(); Locale.setDefault(Locale.US);
Looper.current = Looper.MAIN; SystemClock.now = 0; AndroidUtilities.scheduled.clear();
NotificationCenter.centers = new NotificationCenter[] { new NotificationCenter(), new NotificationCenter() };
NaConfig.preferences = new NaConfig.Preferences(); NaConfig.INSTANCE.hud.enabled = false;
root = new FrameLayout(new Activity()); root.attach();
hud = DownloadSpeedHud.attach(new Activity(), root); label = (TextView) hud.getChildAt(0);
hud.setHostResumed(true);
}
@After public void after() { hud.destroy(); Locale.setDefault(oldLocale); }
private void enable() { NaConfig.INSTANCE.hud.enabled = true; NaConfig.preferences.changed("hud"); }
private void progress(int account, String file, long bytes, long total) { hud.didReceivedNotification(NotificationCenter.fileLoadProgressChanged, account, file, bytes, total); }
private void progress(long bytes) { progress(0, "a", bytes, 20_000); }
@Test public void disabledAttachedHudHasNoObserversOrTicker() {
assertEquals(0, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
assertEquals(View.GONE, label.getVisibility());
}
@Test public void enabledIdleHudListensButDoesNotTick() {
enable(); assertEquals(6, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
assertEquals(View.VISIBLE, hud.getVisibility()); assertEquals(View.GONE, label.getVisibility());
}
@Test public void progressShowsBaselineThenRealBytesPerSecond() {
enable(); progress(5000); assertEquals(View.VISIBLE, label.getVisibility());
assertTrue(label.text.contains("res1")); assertEquals(1, AndroidUtilities.scheduled.size());
AndroidUtilities.advance(500); progress(6000); AndroidUtilities.advance(500);
assertTrue(label.text, label.text.contains("1,000 B/s")); assertNotNull(label.description);
}
@Test public void duplicateAndFrequentEventsAreCoalescedToOneTicker() {
enable(); progress(0);
for (int i = 0; i < 100; i++) progress(0);
assertEquals(1, AndroidUtilities.scheduled.size());
}
@Test public void completionHidesAndImmediatelyCancelsTheTicker() {
enable(); progress(0); hud.didReceivedNotification(NotificationCenter.fileLoaded, 0, "a");
assertEquals(View.GONE, label.getVisibility()); assertTrue(AndroidUtilities.scheduled.isEmpty());
assertEquals(6, NotificationCenter.observerCount());
}
@Test public void failureHidesAndImmediatelyCancelsTheTicker() {
enable(); progress(0); hud.didReceivedNotification(NotificationCenter.fileLoadFailed, 0, "a", 1);
assertEquals(View.GONE, label.getVisibility()); assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void pauseRemovesObserversAndTheTimerAndClearsTheBaseline() {
enable(); progress(4000); hud.setHostResumed(false);
assertEquals(0, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
hud.setHostResumed(true); progress(9000); assertTrue(label.text.contains("res1"));
}
@Test public void preferenceDisableStopsImmediatelyAndReenableStaysIdle() {
enable(); progress(0); NaConfig.INSTANCE.hud.enabled = false; NaConfig.preferences.changed("hud");
assertEquals(0, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
assertEquals(View.GONE, label.getVisibility());
enable(); assertEquals(6, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void selfInvisibilityStopsObservationAndTicking() {
enable(); progress(0); hud.setVisibility(View.INVISIBLE);
assertEquals(0, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
hud.setVisibility(View.VISIBLE); assertEquals(6, NotificationCenter.observerCount());
assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void ancestorInvisibilityStopsObservationAndTicking() {
enable(); progress(0); root.setVisibility(View.GONE);
assertEquals(0, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
root.setVisibility(View.VISIBLE); assertEquals(6, NotificationCenter.observerCount());
assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void hiddenWindowStopsObservationAndTicking() {
enable(); progress(0); hud.windowVisibility(View.GONE);
assertEquals(0, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
hud.windowVisibility(View.VISIBLE); assertEquals(6, NotificationCenter.observerCount());
}
@Test public void detachUnregistersPreferencesObserversAndCallbacks() {
enable(); progress(0); root.removeView(hud);
assertTrue(NaConfig.preferences.listeners.isEmpty()); assertEquals(0, NotificationCenter.observerCount());
assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void reattachRegistersExactlyOnceAndStartsWithNoOldWork() {
enable(); progress(0); root.removeView(hud);
root.addView(hud, new FrameLayout.LayoutParams());
assertEquals(1, NaConfig.preferences.listeners.size()); assertEquals(6, NotificationCenter.observerCount());
assertTrue(AndroidUtilities.scheduled.isEmpty()); assertEquals(View.GONE, label.getVisibility());
}
@Test public void destroyIsIdempotentAndCannotBeResumed() {
enable(); progress(0); hud.destroy(); hud.destroy(); hud.setHostResumed(true); hud.refreshSettings();
assertEquals(0, root.getChildCount()); assertTrue(NaConfig.preferences.listeners.isEmpty());
assertEquals(0, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void noProgressForFifteenSecondsStopsTheTicker() {
enable(); progress(0); AndroidUtilities.advance(15_000);
assertEquals(View.GONE, label.getVisibility()); assertTrue(AndroidUtilities.scheduled.isEmpty());
progress(0); assertTrue(AndroidUtilities.scheduled.isEmpty());
progress(100); assertEquals(View.VISIBLE, label.getVisibility()); assertEquals(1, AndroidUtilities.scheduled.size());
}
@Test public void differentAccountsTrackTheSameFilenameIndependently() {
enable(); progress(0, "a", 0, 20_000); progress(1, "a", 0, 20_000);
AndroidUtilities.advance(1000); assertTrue(label.text, label.text.contains(", 2]"));
hud.didReceivedNotification(NotificationCenter.fileLoaded, 0, "a");
assertTrue(label.text, label.text.contains(", 1]")); assertEquals(1, AndroidUtilities.scheduled.size());
hud.didReceivedNotification(NotificationCenter.fileLoadFailed, 1, "a", 1);
assertEquals(View.GONE, label.getVisibility()); assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void malformedEventsNeverStartWork() {
enable(); hud.didReceivedNotification(1, 0); hud.didReceivedNotification(1, 0, 12, 0L, 1000L);
hud.didReceivedNotification(1, 0, "a", "bad", 1000L); hud.didReceivedNotification(1, 0, "a", 1000L);
hud.didReceivedNotification(123, 0, "a");
assertEquals(View.GONE, label.getVisibility()); assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void backgroundThreadNotificationsAreIgnored() {
enable(); Looper.current = new Looper(); progress(0); Looper.current = Looper.MAIN;
assertEquals(View.GONE, label.getVisibility()); assertTrue(AndroidUtilities.scheduled.isEmpty());
}
@Test public void idleAttachIsDeduplicatedWithoutAnotherViewOrListener() {
DownloadSpeedHud again = DownloadSpeedHud.attach(new Activity(), root);
assertSame(hud, again); assertEquals(1, root.getChildCount()); assertEquals(1, NaConfig.preferences.listeners.size());
enable(); hud.refreshSettings(); hud.refreshSettings(); assertEquals(6, NotificationCenter.observerCount());
}
@Test public void nullPreferenceKeyRefreshesWithoutPolling() {
NaConfig.INSTANCE.hud.enabled = true; NaConfig.preferences.changed(null);
assertEquals(6, NotificationCenter.observerCount()); assertTrue(AndroidUtilities.scheduled.isEmpty());
}
}
