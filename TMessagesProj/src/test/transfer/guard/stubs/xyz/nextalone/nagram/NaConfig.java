package xyz.nextalone.nagram;
public class NaConfig {
public static final NaConfig INSTANCE = new NaConfig();
public final Item enabled = new Item(), threshold = new Item();
public Item getLargeFileGuard() { return enabled; } public Item getLargeFileGuardThresholdMb() { return threshold; }
public static class Item { public boolean bool; public int value; public boolean Bool() { return bool; }
public int Int() { return value; } public void setConfigInt(int v) { value = v; } }
}
