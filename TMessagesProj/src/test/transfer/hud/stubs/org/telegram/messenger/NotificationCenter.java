package org.telegram.messenger;
import java.util.*;
public class NotificationCenter {
public static final int fileLoadProgressChanged = 1, fileLoaded = 2, fileLoadFailed = 3;
public static NotificationCenter[] centers = { new NotificationCenter(), new NotificationCenter() };
public final Map<Integer, Set<NotificationCenterDelegate>> observers = new HashMap<>();
public static NotificationCenter getInstance(int account) { return centers[account]; }
public void addObserver(NotificationCenterDelegate delegate, int id) { observers.computeIfAbsent(id, k -> new HashSet<>()).add(delegate); }
public void removeObserver(NotificationCenterDelegate delegate, int id) { if (observers.containsKey(id)) observers.get(id).remove(delegate); }
public static int observerCount() { int count = 0; for (NotificationCenter c : centers) for (Set<?> delegates : c.observers.values()) count += delegates.size(); return count; }
public interface NotificationCenterDelegate { void didReceivedNotification(int id, int account, Object... args); }
}
