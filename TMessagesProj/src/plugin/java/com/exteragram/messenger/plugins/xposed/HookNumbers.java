package com.exteragram.messenger.plugins.xposed;

import java.lang.reflect.Constructor;
import java.lang.reflect.Member;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Stable numeric ids for {@code (plugin, hook target)} pairs.
 *
 * <p>Ids are handed out once per process and never reused, so a number printed in a log
 * or shown in the UI always points at the same target. The pair itself stays readable via
 * {@link #keyOf(int)}. Ids start at 1; {@link #NONE} means "not assigned yet".
 */
public final class HookNumbers {

    /** Returned when no id has been assigned. Real ids start at 1. */
    public static final int NONE = 0;

    private static final ConcurrentHashMap<String, Integer> IDS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, String> KEYS = new ConcurrentHashMap<>();
    private static final AtomicInteger NEXT = new AtomicInteger(1);

    private HookNumbers() {
    }

    public static String key(String pluginId, String target) {
        return (pluginId == null ? "?" : pluginId) + '|' + (target == null ? "?" : target);
    }

    /** Human-readable target name, e.g. {@code MessagesController.loadMessages}. */
    public static String targetName(Member member) {
        if (member == null) {
            return "?";
        }
        final Class<?> declaring = member.getDeclaringClass();
        final String className = declaring == null ? "?" : declaring.getName();
        final String simple = className.substring(className.lastIndexOf('.') + 1);
        final String name = member instanceof Constructor ? "<init>" : member.getName();
        return simple + '.' + name;
    }

    /** Id for the pair, assigning a new one on first use. Thread-safe and stable. */
    public static int of(String pluginId, String target) {
        final String key = key(pluginId, target);
        final Integer known = IDS.get(key);
        if (known != null) {
            return known;
        }
        final int assigned = IDS.computeIfAbsent(key, ignored -> NEXT.getAndIncrement());
        KEYS.putIfAbsent(assigned, key);
        return assigned;
    }

    public static int of(String pluginId, Member target) {
        return of(pluginId, targetName(target));
    }

    /** Existing id or {@link #NONE}; does not assign anything. */
    public static int peek(String pluginId, String target) {
        final Integer id = IDS.get(key(pluginId, target));
        return id == null ? NONE : id;
    }

    /** {@code plugin|target} for an id, or {@code null} if unknown. */
    public static String keyOf(int id) {
        return KEYS.get(id);
    }

    /** Short log/UI form: {@code #12}, or {@code #?} when unassigned. */
    public static String tag(int id) {
        return id == NONE ? "#?" : "#" + id;
    }

    /** Forget ids of one plugin (call when the plugin is uninstalled). */
    public static void clear(String pluginId) {
        if (pluginId == null) {
            return;
        }
        final String prefix = pluginId + '|';
        for (Map.Entry<String, Integer> entry : IDS.entrySet()) {
            final String key = entry.getKey();
            if (key.startsWith(prefix) && IDS.remove(key, entry.getValue())) {
                KEYS.remove(entry.getValue(), key);
            }
        }
    }

    /**
     * Forget every pair. {@link #NEXT} is intentionally not reset, so ids already printed
     * somewhere never start pointing at a different target.
     */
    public static void clearAll() {
        IDS.clear();
        KEYS.clear();
    }

    public static int size() {
        return IDS.size();
    }
}
