package android.view;

/** No hierarchy, rendering, focus dispatch or window implementation is provided. */
public class View {
    public static final int VISIBLE = 0;
    public static final int INVISIBLE = 4;
    public static final int GONE = 8;

    public boolean attached = true;
    public boolean shown = true;
    public boolean windowFocus = true;
    public int visibility = VISIBLE;

    public boolean isAttachedToWindow() {
        return attached;
    }

    public boolean isShown() {
        return shown && visibility == VISIBLE;
    }

    public int getVisibility() {
        return visibility;
    }

    public boolean hasWindowFocus() {
        return windowFocus;
    }
}
