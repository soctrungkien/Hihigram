package org.telegram.ui.ActionBar;

public interface INavigationLayout {
    BaseFragment getLastFragment();
    android.view.View getView();
    boolean isInPreviewMode();
    boolean isInPassivePreviewMode();
    boolean isPreviewOpenAnimationInProgress();
}
