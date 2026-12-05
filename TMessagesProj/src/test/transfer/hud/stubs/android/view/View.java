package android.view;
import android.content.Context;
public class View implements ViewParent {
public static final int VISIBLE = 0, INVISIBLE = 4, GONE = 8, IMPORTANT_FOR_ACCESSIBILITY_YES = 1;
private int visibility = VISIBLE, windowVisibility = VISIBLE;
private ViewParent parent;
private boolean attached;
public View(Context context) {}
public void setClickable(boolean value) {} public void setFocusable(boolean value) {}
public void setVisibility(int value) { if (value != visibility) { visibility = value; notifyVisibility(this, value); } }
public int getVisibility() { return visibility; }
public int getWindowVisibility() { return windowVisibility; }
public void windowVisibility(int value) { windowVisibility = value; onWindowVisibilityChanged(value); }
public boolean isShown() { return attached && visibility == VISIBLE && (!(parent instanceof View) || ((View) parent).isShown()); }
public ViewParent getParent() { return parent; } public void parent(ViewParent value) { parent = value; }
public void setImportantForAccessibility(int value) {}
public void setBackground(Object value) {}
public void attach() { attached = true; onAttachedToWindow(); }
public void detach() { attached = false; onDetachedFromWindow(); }
public boolean isAttached() { return attached; }
public void notifyVisibility(View changedView, int value) { onVisibilityChanged(changedView, value); }
protected void onAttachedToWindow() {} protected void onDetachedFromWindow() {}
protected void onWindowVisibilityChanged(int value) {}
protected void onVisibilityChanged(View changedView, int value) {}
}
