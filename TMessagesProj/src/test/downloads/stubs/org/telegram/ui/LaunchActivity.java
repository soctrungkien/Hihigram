package org.telegram.ui;

import org.telegram.ui.ActionBar.*;

// Simplified ownership model ONLY. This is not the real pane-aware gate and does not test it.
public class LaunchActivity {
    public static BaseFragment last, included;
    public static LaunchActivity instance = new LaunchActivity();
    public static boolean isResumed = true;
    public java.util.ArrayList<INavigationLayout> sheetFragmentsStack = new java.util.ArrayList<>();

    public INavigationLayout getLayersActionBarLayout() { return null; }
    public INavigationLayout getRightActionBarLayout() { return null; }
    public INavigationLayout getActionBarLayout() { return last != null ? last.layout : null; }
    public static BaseFragment getLastFragment() { return last; }
    public static BaseFragment getLastFragmentIncludeMainTabs() { return included; }
    public static boolean isHihigramActiveFragment(BaseFragment fragment) {
        return fragment != null && (fragment == last || fragment == included)
                && !fragment.isFinished && !fragment.paused && !fragment.sheets
                && fragment.activity != null && !fragment.activity.isFinishing() && !fragment.activity.isDestroyed()
                && fragment.view != null && fragment.view.attached && fragment.view.shown
                && fragment.layout != null && !fragment.layout.transition && !fragment.layout.swipe;
    }
}
