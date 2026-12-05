package android.view;

public class View {
    public boolean attached = true;
    public boolean shown = true;
    public boolean focused = true;

    public boolean isAttachedToWindow() {
        return attached;
    }

    public boolean isShown() {
        return shown;
    }

    public boolean hasWindowFocus() {
        return focused;
    }
}
