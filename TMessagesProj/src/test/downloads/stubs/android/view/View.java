package android.view;

import java.util.ArrayList;

public class View {
    public boolean attached = true, shown = true;
    private final ArrayList<OnAttachStateChangeListener> listeners = new ArrayList<>();

    public boolean isAttachedToWindow() { return attached; }
    public boolean isShown() { return shown; }
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener listener) { listeners.add(listener); }
    public void removeOnAttachStateChangeListener(OnAttachStateChangeListener listener) { listeners.remove(listener); }
    public int listenerCount() { return listeners.size(); }
    public void detach() {
        attached = false;
        for (OnAttachStateChangeListener listener : new ArrayList<>(listeners)) {
            listener.onViewDetachedFromWindow(this);
        }
    }

    public interface OnAttachStateChangeListener {
        void onViewAttachedToWindow(View view);
        void onViewDetachedFromWindow(View view);
    }
}
