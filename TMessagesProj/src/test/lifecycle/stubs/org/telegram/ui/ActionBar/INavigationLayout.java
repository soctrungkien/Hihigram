package org.telegram.ui.ActionBar;

import android.view.View;
import java.util.ArrayList;

public interface INavigationLayout {
    View getView();
    ArrayList<BaseFragment> getFragmentStack();
    BaseFragment getLastFragment();
    boolean isInPreviewMode();
    boolean isTransitionAnimationInProgress();
    boolean isSwipeInProgress();
}
