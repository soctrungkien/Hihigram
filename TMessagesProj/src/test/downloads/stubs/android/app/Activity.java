package android.app;

// Test-only lifecycle flags; no Android runtime.
public class Activity {
    public boolean finishing, destroyed;
    public boolean isFinishing() { return finishing; }
    public boolean isDestroyed() { return destroyed; }
}
