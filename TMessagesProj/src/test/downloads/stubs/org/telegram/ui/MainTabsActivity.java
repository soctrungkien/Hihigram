package org.telegram.ui;

import org.telegram.ui.ActionBar.BaseFragment;

public class MainTabsActivity extends BaseFragment {
    public BaseFragment getCurrentVisibleFragment() { return LaunchActivity.included; }
}
