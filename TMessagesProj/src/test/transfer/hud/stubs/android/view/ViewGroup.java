package android.view;
import android.content.Context;
import java.util.ArrayList;
public class ViewGroup extends View {
protected final ArrayList<View> children = new ArrayList<>();
public ViewGroup(Context context) { super(context); }
public void setClipChildren(boolean value) {} public void setClipToPadding(boolean value) {}
public void addView(View view, Object params) { children.add(view); view.parent(this); if (isAttached()) view.attach(); }
public void removeView(View view) { if (children.remove(view)) { view.detach(); view.parent(null); } }
public int getChildCount() { return children.size(); }
public View getChildAt(int i) { return children.get(i); }
@Override public void attach() { super.attach(); for (View child : new ArrayList<>(children)) child.attach(); }
@Override public void detach() { for (View child : new ArrayList<>(children)) child.detach(); super.detach(); }
@Override public void notifyVisibility(View changed, int value) { super.notifyVisibility(changed, value); for (View child : new ArrayList<>(children)) child.notifyVisibility(changed, value); }
}
