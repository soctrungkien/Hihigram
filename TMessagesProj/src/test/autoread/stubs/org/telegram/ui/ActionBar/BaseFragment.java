package org.telegram.ui.ActionBar;

public class BaseFragment {
    public static boolean hasSheets(BaseFragment fragment) {
        return fragment instanceof org.telegram.ui.ChatActivity
                && ((org.telegram.ui.ChatActivity) fragment).sheets;
    }
}
