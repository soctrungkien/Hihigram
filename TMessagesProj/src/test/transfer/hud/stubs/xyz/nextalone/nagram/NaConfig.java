package xyz.nextalone.nagram;
import android.content.SharedPreferences;
import java.util.*;
public class NaConfig {
public static final NaConfig INSTANCE = new NaConfig();
public static Preferences preferences = new Preferences();
public final Item hud = new Item();
public Item getDownloadSpeedHud() { return hud; }
public static Preferences getPreferences() { return preferences; }
public static class Item { public boolean enabled; public boolean Bool() { return enabled; } public String getKey() { return "hud"; } }
public static class Preferences implements SharedPreferences {
public final Set<OnSharedPreferenceChangeListener> listeners = new HashSet<>();
public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { listeners.add(l); }
public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { listeners.remove(l); }
public void changed(String key) { for (OnSharedPreferenceChangeListener l : new ArrayList<>(listeners)) l.onSharedPreferenceChanged(this, key); }
}
}
