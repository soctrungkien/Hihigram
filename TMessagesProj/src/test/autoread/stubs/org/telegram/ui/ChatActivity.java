package org.telegram.ui;

/** Screen-state double. A generated subclass separately runs two extracted open-attempt methods. */
public class ChatActivity extends org.telegram.ui.ActionBar.BaseFragment {
    public static final int MODE_DEFAULT = 0;
    public int account, mode;
    public long did, topic, thread;
    public boolean isFullyVisible = true, openAnimationEnded = true;
    public boolean isFinished, finishing, paused, removing, bubble, preview, passive, isInsideContainer;
    public boolean scheduled, report, secret, isTopic, threadChat, botForum, feed, story, sheets;
    public android.app.Activity activity = new LaunchActivity();
    public android.view.View view = new android.view.View();
    public android.app.Dialog dialog;
    public Navigation navigation = new Navigation();

    public static class Navigation {
        public boolean preview, transition, swipe;

        public boolean isInPreviewMode() {
            return preview;
        }

        public boolean isTransitionAnimationInProgress() {
            return transition;
        }

        public boolean isSwipeInProgress() {
            return swipe;
        }
    }

    public int getCurrentAccount() { return account; }
    public long getDialogId() { return did; }
    public boolean isFinishing() { return finishing; }
    public boolean isPaused() { return paused; }
    public boolean isLastFragment() { return navigation != null && LaunchActivity.active == this; }
    public android.app.Activity getParentActivity() { return activity; }
    public boolean isInPreviewMode() { return preview; }
    public boolean getInPassivePreviewMode() { return passive; }
    public Navigation getParentLayout() { return navigation; }
    public int getChatMode() { return mode; }
    public boolean isInScheduleMode() { return scheduled; }
    public boolean isReport() { return report; }
    public boolean isSecretChat() { return secret; }
    public long getTopicId() { return topic; }
    public long getThreadId() { return thread; }
    public boolean isThreadChat() { return threadChat; }
    public boolean isInBotForumMode() { return botForum; }
    public boolean isFeedSearch() { return feed; }
    public boolean hasStoryViewer() { return story; }
    public android.app.Dialog getVisibleDialog() { return dialog; }
    public android.view.View getFragmentView() { return view; }
    public boolean isRemovingFromStack() { return removing; }
    public boolean isInBubbleMode() { return bubble; }
}
