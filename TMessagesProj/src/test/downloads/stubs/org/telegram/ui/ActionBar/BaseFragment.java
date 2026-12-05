package org.telegram.ui.ActionBar;

import android.app.Activity;
import android.view.View;
import android.content.DialogInterface;

public class BaseFragment {
    public boolean isFinished, paused, sheets, rejectDialog, throwDialog;
    public int account, dialogShows;
    public Activity activity = new Activity();
    public View view = new View();
    public Layout layout = new Layout();
    public AlertDialog visible;

    public boolean isInPreviewMode() { return false; }
    public boolean getInPassivePreviewMode() { return false; }
    public boolean isPaused() { return paused; }
    public static boolean hasSheets(BaseFragment fragment) { return fragment.sheets; }
    public int getCurrentAccount() { return account; }
    public Activity getParentActivity() { return activity; }
    public View getFragmentView() { return view; }
    public Layout getParentLayout() { return layout; }
    public Object getResourceProvider() { return null; }
    public AlertDialog getVisibleDialog() { return visible; }
    public AlertDialog showDialog(AlertDialog dialog) { return showDialog(dialog, null); }
    public AlertDialog showDialog(AlertDialog dialog, DialogInterface.OnDismissListener listener) {
        if (throwDialog) throw new IllegalStateException("show failed");
        if (rejectDialog) return null;
        dialogShows++;
        visible = dialog;
        dialog.showing = true;
        dialog.dismissed = dismissed -> {
            if (listener != null) listener.onDismiss(dismissed);
            if (visible == dismissed) visible = null;
        };
        return dialog;
    }

    public static class Layout implements INavigationLayout {
        public boolean transition, swipe;
        public BaseFragment getLastFragment() { return org.telegram.ui.LaunchActivity.last; }
        public View getView() { return new View(); }
        public boolean isInPreviewMode() { return false; }
        public boolean isInPassivePreviewMode() { return false; }
        public boolean isPreviewOpenAnimationInProgress() { return false; }
        public boolean isTransitionAnimationInProgress() { return transition; }
        public boolean isSwipeInProgress() { return swipe; }
    }
}
