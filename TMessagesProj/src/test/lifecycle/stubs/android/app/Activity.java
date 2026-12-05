package android.app;

/** Mutable state only; not Android's activity lifecycle. */
public class Activity {
    public boolean finishing;
    public boolean destroyed;

    public boolean isFinishing() {
        return finishing;
    }

    public boolean isDestroyed() {
        return destroyed;
    }
}
