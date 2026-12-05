package org.telegram.ui;

import android.app.Activity;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import java.util.ArrayList;

/**
 * Structural gate substitute only; does NOT validate the full LaunchActivity implementation.
 * Models its pane precedence and allows explicit rejection to prove the helper delegates to it.
 */
public class LaunchActivity extends Activity {
    public static LaunchActivity instance;
    public static boolean isResumed = true;
    public static boolean gateAllowed = true;
    public static int gateChecks;
    public final ArrayList<INavigationLayout> sheetFragmentsStack = new ArrayList<>();
    public INavigationLayout primary = new INavigationLayout(), layers, right;
    public boolean drawer, coveringViewer, passcodeVisible;

    public INavigationLayout getActionBarLayout() {
        return sheetFragmentsStack.isEmpty() ? primary : sheetFragmentsStack.get(sheetFragmentsStack.size() - 1);
    }
    public INavigationLayout getLayersActionBarLayout() { return layers; }
    public INavigationLayout getRightActionBarLayout() { return right; }

    public static boolean isHihigramActiveFragment(BaseFragment fragment) {
        gateChecks++;
        if (!gateAllowed || fragment == null || fragment.isFinished || fragment.isFinishing() || fragment.isPaused()
                || fragment.isRemovingFromStack() || fragment.isInPreviewMode() || fragment.getInPassivePreviewMode()
                || fragment.getParentActivity() == null || fragment.getParentActivity().isFinishing()
                || fragment.getParentActivity().isDestroyed()) return false;
        INavigationLayout parent = fragment.getParentLayout();
        if (fragment.view == null || !fragment.view.isAttachedToWindow() || !fragment.view.isShown() || parent == null
                || parent.isInPreviewMode() || parent.isTransitionAnimationInProgress() || parent.isSwipeInProgress()
                || BaseFragment.hasSheets(fragment) || fragment.hasStoryViewer()) return false;
        if (!(fragment.activity instanceof LaunchActivity)) return false;
        LaunchActivity activity = (LaunchActivity) fragment.activity;
        if (activity.drawer || activity.coveringViewer || activity.passcodeVisible) return false;
        INavigationLayout active;
        if (!activity.sheetFragmentsStack.isEmpty()) {
            active = activity.sheetFragmentsStack.get(activity.sheetFragmentsStack.size() - 1);
        } else if (activity.layers != null && activity.layers.getLastFragment() != null) {
            active = activity.layers;
        } else if (activity.right != null && activity.right.getView().isShown() && activity.right.getLastFragment() != null) {
            BaseFragment primary = activity.primary == null ? null : activity.primary.getLastFragment();
            if (primary != null && (primary.sheets || primary.story || primary.visible != null && primary.visible.isShowing())) return false;
            active = activity.right;
        } else {
            active = activity.primary;
        }
        if (active == null || !active.getView().isShown() || active.isInPreviewMode()
                || active.isTransitionAnimationInProgress() || active.isSwipeInProgress()) return false;
        BaseFragment top = active.getLastFragment();
        if (top == null || top.isFinished || top.isFinishing() || top.isPaused() || top.sheets || top.story) return false;
        return top == fragment || top instanceof MainTabsActivity && ((MainTabsActivity) top).getCurrentVisibleFragment() == fragment;
    }
}
