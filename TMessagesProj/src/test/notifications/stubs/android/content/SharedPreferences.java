package android.content;
import java.util.Map;
public interface SharedPreferences {
    boolean getBoolean(String k, boolean d); int getInt(String k, int d); String getString(String k, String d);
    boolean contains(String k); Map<String, ?> getAll(); Editor edit();
    interface Editor { Editor putBoolean(String k, boolean v); Editor putInt(String k, int v); Editor putString(String k, String v); Editor remove(String k); void apply(); }
}
