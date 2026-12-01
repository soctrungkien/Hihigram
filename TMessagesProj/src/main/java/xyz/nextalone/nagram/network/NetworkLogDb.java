package xyz.nextalone.nagram.network;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class NetworkLogDb {

    private static final int MAX_LOGS = 1000;
    private static final List<NetworkLogItem> logs = Collections.synchronizedList(new ArrayList<>());

    public static synchronized void init() {
        // No-op: in-memory storage, ObjectBox dependency removed.
    }

    private static List<NetworkLogItem> getLogs() {
        return logs;
    }

    public static void save(NetworkLogItem item) {
        synchronized (logs) {
            logs.add(0, item);
            if (logs.size() > MAX_LOGS) {
                while (logs.size() > MAX_LOGS) {
                    logs.remove(logs.size() - 1);
                }
            }
        }
    }

    public static List<NetworkLogItem> getAll() {
        synchronized (logs) {
            return new ArrayList<>(logs);
        }
    }

    public static List<NetworkLogItem> search(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getAll();
        }

        int statusCode = parseStatusCode(keyword);
        List<NetworkLogItem> result = new ArrayList<>();
        synchronized (logs) {
            for (NetworkLogItem log : logs) {
                boolean match = false;
                if (log.url != null && log.url.toLowerCase().contains(keyword.toLowerCase())) match = true;
                if (log.method != null && log.method.toLowerCase().contains(keyword.toLowerCase())) match = true;
                if (log.responseBody != null && log.responseBody.toLowerCase().contains(keyword.toLowerCase())) match = true;
                if (statusCode >= 0 && log.statusCode == statusCode) match = true;
                if (match) result.add(log);
            }
        }
        return result;
    }

    private static int parseStatusCode(String keyword) {
        try {
            return Integer.parseInt(keyword.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static void clearAll() {
        synchronized (logs) {
            logs.clear();
        }
    }

    public static long getCount() {
        synchronized (logs) {
            return logs.size();
        }
    }

    public static void close() {
        // No-op.
    }
}
