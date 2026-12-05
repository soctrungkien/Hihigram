package org.telegram.ui;

import org.telegram.ui.ActionBar.BaseFragment;

public final class MainTabsActivity extends BaseFragment {
    public BaseFragment currentChild;

    public BaseFragment getCurrentVisibleFragment() {
        return currentChild;
    }
}
