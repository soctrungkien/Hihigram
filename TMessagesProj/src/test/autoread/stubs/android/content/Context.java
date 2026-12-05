package android.content;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** No disk access. Namespaces and signed keys remain exactly as chosen by production. */
public class Context {
    public static final int MODE_PRIVATE = 0;
    private final Map<String, MemoryPreferences> preferences = new HashMap<>();
    public int lookups;

    public SharedPreferences getSharedPreferences(String name, int mode) {
        lookups++;
        return preferences.computeIfAbsent(name, ignored -> new MemoryPreferences());
    }

    public Map<String, Map<String, Object>> snapshotPreferences() {
        Map<String, Map<String, Object>> result = new HashMap<>();
        preferences.forEach((name, values) -> result.put(name, new HashMap<>(values.values)));
        return result;
    }

    public int editCount() {
        return preferences.values().stream().mapToInt(values -> values.edits).sum();
    }

    public int applyCount() {
        return preferences.values().stream().mapToInt(values -> values.applies).sum();
    }

    public static class MemoryPreferences implements SharedPreferences {
        // Tests can inject corrupt values to exercise the helper's fail-closed rule handling.
        public final Map<String, Object> values = new HashMap<>();
        public int edits, applies;

        @Override
        public int getInt(String key, int fallback) {
            Object value = values.get(key);
            return value == null ? fallback : (Integer) value;
        }

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(values);
        }

        @Override
        public Editor edit() {
            edits++;
            return new Editor() {
                private final Map<String, Integer> pending = new HashMap<>();
                private final Set<String> removed = new HashSet<>();
                private boolean clear;

                @Override
                public Editor remove(String key) {
                    removed.add(key);
                    return this;
                }

                @Override
                public Editor putInt(String key, int value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor clear() {
                    clear = true;
                    return this;
                }

                @Override
                public void apply() {
                    applies++;
                    if (clear) {
                        values.clear();
                    }
                    removed.forEach(values::remove);
                    values.putAll(pending);
                }
            };
        }
    }
}
