package android.content;
public interface SharedPreferences {
void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l);
void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l);
interface OnSharedPreferenceChangeListener { void onSharedPreferenceChanged(SharedPreferences p, String key); }
}
