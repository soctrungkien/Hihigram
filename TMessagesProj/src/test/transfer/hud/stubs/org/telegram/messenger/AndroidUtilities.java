package org.telegram.messenger;
import java.util.*;
import android.os.SystemClock;
public class AndroidUtilities {
public static final HashMap<Runnable, Long> scheduled = new HashMap<>();
public static int dp(float value) { return (int) value; }
public static void cancelRunOnUIThread(Runnable runnable) { scheduled.remove(runnable); }
public static void runOnUIThread(Runnable runnable) { runnable.run(); }
public static void runOnUIThread(Runnable runnable, long delay) { scheduled.put(runnable, SystemClock.now + delay); }
public static void advance(long ms) {
long target = SystemClock.now + ms;
while (true) {
Map.Entry<Runnable, Long> first = null;
for (Map.Entry<Runnable, Long> entry : scheduled.entrySet()) if (first == null || entry.getValue() < first.getValue()) first = entry;
if (first == null || first.getValue() > target) break;
Runnable runnable = first.getKey(); SystemClock.now = first.getValue(); scheduled.remove(runnable); runnable.run();
}
SystemClock.now = target;
}
}
