package app.exteraless.plugins;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Null-safe helpers for org.json access.
 *
 * <p>{@code JSONObject.optString(name, null)} returns the fallback for a JSON
 * {@code null} too, but {@code opt()} then hands back {@link JSONObject#NULL},
 * and {@code String.valueOf} turns that into the literal "null". These helpers
 * return a real Java null instead, so metadata such as {@code __sdk_version__}
 * is not read as the string "null".
 */
public final class JsonUtils {

    private JsonUtils() {
    }

    public static String optStringOrNull(JSONObject json, String key) {
        if (json == null || key == null || json.isNull(key)) {
            return null;
        }
        String value = json.optString(key, null);
        if (value == null || value.isEmpty()) {
            return null;
        }
        return value;
    }

    public static String optStringOrNull(JSONArray array, int index) {
        if (array == null || array.isNull(index)) {
            return null;
        }
        String value = array.optString(index, null);
        return value == null || value.isEmpty() ? null : value;
    }
}
