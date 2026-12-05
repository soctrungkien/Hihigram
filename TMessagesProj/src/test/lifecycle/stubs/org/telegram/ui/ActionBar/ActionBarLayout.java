package org.telegram.ui.ActionBar;

import android.view.View;
import java.util.ArrayList;

/** Stack/getter double, not navigation or transition behavior. */
public final class ActionBarLayout implements INavigationLayout {
    public final View view = new View();
    public final ArrayList<BaseFragment> stack = new ArrayList<>();
    public boolean preview;
    public boolean transition;
    public boolean swipe;
    public boolean hostedSheetShown;

    public View getView() { return view; }
    public ArrayList<BaseFragment> getFragmentStack() { return stack; }
    public BaseFragment getLastFragment() { return stack.isEmpty() ? null : stack.get(stack.size() - 1); }
    public boolean isInPreviewMode() { return preview; }
    public boolean isTransitionAnimationInProgress() { return transition; }
    public boolean isSwipeInProgress() { return swipe; }
}
