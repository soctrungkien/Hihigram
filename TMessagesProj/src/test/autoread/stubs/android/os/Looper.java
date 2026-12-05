package android.os;

/** An explicit UI-thread gate, not a message queue or a real Android Looper. */
public class Looper {
    private static final Looper MAIN = new Looper();
    public static boolean ui = true;

    public static Looper myLooper() {
        return ui ? MAIN : null;
    }

    public static Looper getMainLooper() {
        return MAIN;
    }
}
