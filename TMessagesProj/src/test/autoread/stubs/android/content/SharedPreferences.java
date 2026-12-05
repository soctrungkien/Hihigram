package android.content;

import java.util.Map;

/** Only the preference operations used by the real helper. */
public interface SharedPreferences {
    int getInt(String key, int fallback);
    Map<String, ?> getAll();
    Editor edit();

    interface Editor {
        Editor remove(String key);
        Editor putInt(String key, int value);
        Editor clear();
        void apply();
    }
}
