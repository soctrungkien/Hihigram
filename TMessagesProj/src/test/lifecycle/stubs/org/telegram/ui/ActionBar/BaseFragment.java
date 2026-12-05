package org.telegram.ui.ActionBar;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;

/** Getter/state double. No lifecycle propagation, Android rendering or callbacks. */
public class BaseFragment {
    public boolean isFinished;
    public boolean finishing;
    public boolean paused;
    public boolean removing;
    public boolean preview;
    public boolean passivePreview;
    public boolean sheetShown;
    public boolean storyShown;
    public Activity activity;
    public View view = new View();
    public INavigationLayout parent;
    public Dialog dialog;

    public boolean isFinishing() { return finishing; }
    public boolean isPaused() { return paused; }
    public boolean isRemovingFromStack() { return removing; }
    public boolean isInPreviewMode() { return preview; }
    public boolean getInPassivePreviewMode() { return passivePreview; }
    public Activity getParentActivity() { return activity; }
    public View getFragmentView() { return view; }
    public INavigationLayout getParentLayout() { return parent; }
    public Dialog getVisibleDialog() { return dialog; }
    public boolean hasStoryViewer() { return storyShown; }

    // Model the two independent inputs of BaseFragment.hasSheets, not its implementation/runtime.
    public static boolean hasSheets(BaseFragment fragment) {
        return fragment != null && (fragment.sheetShown
                || fragment.parent instanceof ActionBarLayout
                && ((ActionBarLayout) fragment.parent).hostedSheetShown);
    }
}
