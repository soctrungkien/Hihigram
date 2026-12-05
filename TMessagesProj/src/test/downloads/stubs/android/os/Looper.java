package android.os;

// Deterministic identity check, not a real main-thread event loop.
public class Looper {
    public static final Looper MAIN = new Looper();
    public static Looper current = MAIN;
    public static Looper myLooper() { return current; }
    public static Looper getMainLooper() { return MAIN; }
}
