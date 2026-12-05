package android.app;
public class Activity { public boolean finishing, destroyed, focus = true;
public boolean isFinishing() { return finishing; } public boolean isDestroyed() { return destroyed; }
public boolean hasWindowFocus() { return focus; } }
