package org.telegram.ui.ActionBar;

import android.app.Activity;
import android.view.View;
import android.content.DialogInterface;

public class BaseFragment {
    public boolean isFinished, finishing, removing, paused, sheets, story, preview, passivePreview;
    public boolean rejectDialog, throwDialog;
    public int account, dialogShows;
    public Activity activity;
    public View view = new View();
    public INavigationLayout layout = new INavigationLayout();
    public AlertDialog visible;

    public boolean isPaused() { return paused; }
    public boolean isFinishing() { return finishing; }
    public boolean isRemovingFromStack() { return removing; }
    public boolean isInPreviewMode() { return preview; }
    public boolean getInPassivePreviewMode() { return passivePreview || layout != null && layout.passivePreview; }
    public boolean hasStoryViewer() { return story; }
    public static boolean hasSheets(BaseFragment fragment) { return fragment != null && fragment.sheets; }
    public int getCurrentAccount() { return account; }
    public Activity getParentActivity() { return activity; }
    public View getFragmentView() { return view; }
    public INavigationLayout getParentLayout() { return layout; }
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
}
