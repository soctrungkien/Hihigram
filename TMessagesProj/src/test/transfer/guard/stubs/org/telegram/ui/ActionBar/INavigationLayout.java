package org.telegram.ui.ActionBar;

import android.view.View;
import java.util.ArrayList;
import java.util.List;

public class INavigationLayout {
    public boolean transition, swipe, preview, passivePreview, previewAnimation;
    public final List<BaseFragment> stack = new ArrayList<>();
    public final View view = new View();

    public boolean isTransitionAnimationInProgress() { return transition; }
    public boolean isSwipeInProgress() { return swipe; }
    public boolean isInPreviewMode() { return preview; }
    public boolean isInPassivePreviewMode() { return passivePreview; }
    public boolean isPreviewOpenAnimationInProgress() { return previewAnimation; }
    public List<BaseFragment> getFragmentStack() { return stack; }
    public BaseFragment getLastFragment() { return stack.isEmpty() ? null : stack.get(stack.size() - 1); }
    public View getView() { return view; }
}
