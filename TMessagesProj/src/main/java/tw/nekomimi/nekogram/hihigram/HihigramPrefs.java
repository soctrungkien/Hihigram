package tw.nekomimi.nekogram.hihigram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import tw.nekomimi.nekogram.NekoConfig;

/**
 * Shared preference store for tools ported into Hihigram from other clients.
 * Values live in the existing {@code nkmrcfg} preference file (the same file
 * used by NaConfig/NekoConfig) and every key is prefixed with {@code Hihigram}
 * so they never collide with upstream keys, show up in Labs and follow the
 * standard settings backup/reset path.
 */
public final class HihigramPrefs {
    public static final String PREFS_NAME = "nkmrcfg";

    private static volatile SharedPreferences preferences;

    private HihigramPrefs() {
    }

    public static synchronized SharedPreferences get() {
        if (preferences == null) {
            Context context = ApplicationLoader.applicationContext;
            if (context != null) {
                preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            }
        }
        return preferences;
    }

    public static boolean getBool(String key, boolean defaultValue) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return defaultValue;
        }
        try {
            return prefs.getBoolean(key, defaultValue);
        } catch (ClassCastException ignored) {
            return defaultValue;
        }
    }

    public static boolean setBool(String key, boolean value) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return false;
        }
        prefs.edit().putBoolean(key, value).apply();
        return value;
    }

    public static boolean toggleBool(String key, boolean defaultValue) {
        boolean next = !getBool(key, defaultValue);
        setBool(key, next);
        return next;
    }

    public static boolean getBoolForAccount(String key, int account, boolean defaultValue) {
        return getBool(key + "_" + account, defaultValue);
    }

    public static void setBoolForAccount(String key, int account, boolean value) {
        setBool(key + "_" + account, value);
    }

    public static int getInt(String key, int defaultValue) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return defaultValue;
        }
        try {
            return prefs.getInt(key, defaultValue);
        } catch (ClassCastException ignored) {
            String raw = getString(key, null);
            if (raw != null) {
                try {
                    return Integer.parseInt(raw);
                } catch (NumberFormatException ignored2) {
                }
            }
            return defaultValue;
        }
    }

    public static int setInt(String key, int value) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return value;
        }
        prefs.edit().putInt(key, value).apply();
        return value;
    }

    public static long getLong(String key, long defaultValue) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return defaultValue;
        }
        try {
            return prefs.getLong(key, defaultValue);
        } catch (ClassCastException ignored) {
            return defaultValue;
        }
    }

    public static void setLong(String key, long value) {
        SharedPreferences prefs = get();
        if (prefs != null) {
            prefs.edit().putLong(key, value).apply();
        }
    }

    public static float getFloat(String key, float defaultValue) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return defaultValue;
        }
        try {
            return prefs.getFloat(key, defaultValue);
        } catch (ClassCastException ignored) {
            return defaultValue;
        }
    }

    public static void setFloat(String key, float value) {
        SharedPreferences prefs = get();
        if (prefs != null) {
            prefs.edit().putFloat(key, value).apply();
        }
    }

    public static String getString(String key, String defaultValue) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return defaultValue;
        }
        try {
            return prefs.getString(key, defaultValue);
        } catch (ClassCastException ignored) {
            return defaultValue;
        }
    }

    public static String setString(String key, String value) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return value;
        }
        prefs.edit().putString(key, value).apply();
        return value;
    }

    public static Set<String> getStringSet(String key) {
        SharedPreferences prefs = get();
        if (prefs == null) {
            return Collections.emptySet();
        }
        try {
            Set<String> value = prefs.getStringSet(key, null);
            return value == null ? Collections.emptySet() : value;
        } catch (ClassCastException ignored) {
            return Collections.emptySet();
        }
    }

    public static void setStringSet(String key, Set<String> value) {
        SharedPreferences prefs = get();
        if (prefs != null) {
            prefs.edit().putStringSet(key, value).apply();
        }
    }

    public static void remove(String key) {
        SharedPreferences prefs = get();
        if (prefs != null) {
            prefs.edit().remove(key).apply();
        }
    }

    /** Parses a comma-separated preference into an ordered, trimmed set. */
    public static Set<String> parseCsv(String raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw == null || raw.trim().isEmpty()) {
            return result;
        }
        for (String part : raw.split(",")) {
            String value = part.trim();
            if (!value.isEmpty()) {
                result.add(value);
            }
        }
        return result;
    }

    public static String joinCsv(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String trimmed = value.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(trimmed);
        }
        return builder.toString();
    }

    public static Set<String> getCsvSet(String key) {
        return parseCsv(getString(key, ""));
    }

    public static void setCsvSet(String key, Collection<String> values) {
        setString(key, joinCsv(values));
    }

    public static boolean isCsvMember(String key, String token) {
        return token != null && getCsvSet(key).contains(token);
    }

    public static boolean toggleCsvMember(String key, String token) {
        if (token == null) {
            return false;
        }
        Set<String> values = new LinkedHashSet<>(getCsvSet(key));
        boolean added;
        if (values.contains(token)) {
            values.remove(token);
            added = false;
        } else {
            values.add(token);
            added = true;
        }
        setCsvSet(key, values);
        return added;
    }

    public static void clear() {
        SharedPreferences prefs = get();
        if (prefs != null) {
            prefs.edit().clear().apply();
        }
    }

    public static void addListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        SharedPreferences prefs = get();
        if (prefs != null) {
            prefs.registerOnSharedPreferenceChangeListener(listener);
        }
    }

    public static void removeListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        SharedPreferences prefs = get();
        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(listener);
        }
    }
}
