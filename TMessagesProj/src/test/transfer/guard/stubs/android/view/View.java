package android.view;
import java.util.ArrayList;
public class View {
public boolean attached = true, shown = true, focus = true;
public boolean hasWindowFocus() { return focus; }
private final ArrayList<OnAttachStateChangeListener> listeners = new ArrayList<>();
public boolean isAttachedToWindow() { return attached; } public boolean isShown() { return shown; }
public void addOnAttachStateChangeListener(OnAttachStateChangeListener l) { listeners.add(l); }
public void removeOnAttachStateChangeListener(OnAttachStateChangeListener l) { listeners.remove(l); }
public int listenerCount() { return listeners.size(); }
public void detach() { attached = false; for (OnAttachStateChangeListener l : new ArrayList<>(listeners)) l.onViewDetachedFromWindow(this); }
public interface OnAttachStateChangeListener { void onViewAttachedToWindow(View view); void onViewDetachedFromWindow(View view); }
}
