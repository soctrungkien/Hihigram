package org.telegram.ui;

import org.telegram.ui.ActionBar.BaseFragment;

/**
 * Structural gate double, not the real activity/pane implementation. Tests set the shared gate's
 * active fragment independently of the legacy primary-pane top to catch using the wrong API.
 */
public class LaunchActivity extends android.app.Activity {
    public static BaseFragment active;
    public static BaseFragment top;
    public static boolean drawerOpen;
    public static int gateCalls, legacyCalls;

    public static boolean isHihigramActiveFragment(BaseFragment fragment) {
        gateCalls++;
        if (!(fragment instanceof ChatActivity)) {
            return false;
        }
        ChatActivity chat = (ChatActivity) fragment;
        if (chat.isFinished || chat.isFinishing() || chat.isPaused() || chat.isRemovingFromStack()
                || chat.isInPreviewMode() || chat.getInPassivePreviewMode()
                || !(chat.getParentActivity() instanceof LaunchActivity)
                || chat.getParentActivity().isFinishing() || chat.getParentActivity().isDestroyed()) {
            return false;
        }
        android.view.View view = chat.getFragmentView();
        ChatActivity.Navigation parent = chat.getParentLayout();
        return view != null && view.isAttachedToWindow() && view.isShown() && parent != null
                && !parent.isInPreviewMode() && !parent.isTransitionAnimationInProgress()
                && !parent.isSwipeInProgress() && !BaseFragment.hasSheets(chat) && !chat.hasStoryViewer()
                && !drawerOpen && fragment == active;
    }

    public static BaseFragment getLastFragmentIncludeMainTabs() {
        legacyCalls++;
        return top;
    }
}
