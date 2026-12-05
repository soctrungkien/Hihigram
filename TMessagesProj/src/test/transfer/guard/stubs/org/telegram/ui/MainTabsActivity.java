package org.telegram.ui;

import org.telegram.ui.ActionBar.BaseFragment;

public class MainTabsActivity extends BaseFragment {
    public BaseFragment selected;
    public BaseFragment getCurrentVisibleFragment() { return selected; }
}
