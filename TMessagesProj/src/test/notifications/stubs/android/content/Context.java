package android.content;
import java.util.*;
public class Context {
    public static final int MODE_PRIVATE=0;
    private final Map<String, SharedPreferences> prefs=new HashMap<>();
    public SharedPreferences getSharedPreferences(String n,int m) { return prefs.computeIfAbsent(n,k->new Prefs()); }
    static class Prefs implements SharedPreferences {
        final Map<String,Object> map=new HashMap<>();
        public boolean getBoolean(String k,boolean d) { return (Boolean)map.getOrDefault(k,d); }
        public int getInt(String k,int d) { return (Integer)map.getOrDefault(k,d); }
        public String getString(String k,String d) { return (String)map.getOrDefault(k,d); }
        public boolean contains(String k) { return map.containsKey(k); }
        public Map<String,?> getAll() { return new HashMap<>(map); }
        public Editor edit() { return new Editor() {
            public Editor putBoolean(String k,boolean v) { map.put(k,v);return this; }
            public Editor putInt(String k,int v) { map.put(k,v);return this; }
            public Editor putString(String k,String v) { map.put(k,v);return this; }
            public Editor remove(String k) { map.remove(k);return this; }
            public void apply() {}
        }; }
    }
}
