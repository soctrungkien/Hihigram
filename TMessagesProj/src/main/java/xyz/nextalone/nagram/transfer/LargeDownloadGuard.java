package xyz.nextalone.nagram.transfer;

import android.os.Looper;
import android.text.TextUtils;
import android.view.View;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ImageLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.MainTabsActivity;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.HashMap;

import xyz.nextalone.nagram.NaConfig;

/**
 * Confirmation at an EXPLICIT MANUAL UI action, before its first enqueue/state change.
 *
 * FileLoader priorities are NOT a manual-intent flag: players use HIGH and queue reordering uses
 * NORMAL_UP. Consequently this helper must not be inserted into FileLoader.loadFile, image binding,
 * autoplay, streaming, queue restoration, or DownloadController's auto-download path.
 *
 * Put the entire manual action (including loading flags/progress UI) in the continuation, preserving
 * its original Document, parent object, priority and cache type. It runs immediately if no guard is
 * needed, or exactly once after approval. Cancel/dismiss/navigation never enqueue anything. Do not
 * recursively call the guarded entry point from the continuation. No MessageObject/TL copies are made.
 */
public final class LargeDownloadGuard {
    public static final int DEFAULT_THRESHOLD_MB = 100;
    public static final long BYTES_PER_MB = 1_000_000L;
    private static final int[] THRESHOLD_CHOICES_MB = {50, 100, 500, 1000};
    // Main-thread only. Repeated taps on the same (account slot, owner user ID, file) are coalesced.
    private static final HashMap<String, Pending> pending = new HashMap<>();

    private LargeDownloadGuard() {
    }

    /** The preference is an actual decimal MB value, NEVER an index into the choices array. */
    public static int getThresholdMb() {
        int value = NaConfig.INSTANCE.getLargeFileGuardThresholdMb().Int();
        return value > 0 ? value : DEFAULT_THRESHOLD_MB;
    }

    public static long getThresholdBytes() {
        return getThresholdMb() * BYTES_PER_MB;
    }

    public static int[] getThresholdChoicesMb() {
        return THRESHOLD_CHOICES_MB.clone();
    }

    public static String getThresholdLabel() {
        return LocaleController.formatString(R.string.HihigramTransferThresholdValue, getThresholdMb());
    }

    /** Settings hook that persists 50/100/500/1000 MB instead of ConfigCellSelectBox's indices. */
    public static void showThresholdPicker(BaseFragment fragment, Runnable onChanged) {
        requireUiThread();
        BaseFragment owner = fragment != null ? fragment : resolveOwner();
        if (!isActive(owner) || hasVisibleDialog(owner)) {
            return;
        }
        int account = owner.getCurrentAccount();
        long ownerId = getOwnerId(account);
        if (ownerId <= 0) {
            return;
        }
        CharSequence[] labels = new CharSequence[THRESHOLD_CHOICES_MB.length];
        int selected = getThresholdMb();
        for (int i = 0; i < labels.length; i++) {
            String label = LocaleController.formatString(R.string.HihigramTransferThresholdValue, THRESHOLD_CHOICES_MB[i]);
            labels[i] = THRESHOLD_CHOICES_MB[i] == selected
                    ? LocaleController.formatString(R.string.HihigramTransferThresholdSelected, label) : label;
        }
        int[] choice = {-1};
        Pending request = new Pending(null, account, ownerId, owner, () -> {
            NaConfig.INSTANCE.getLargeFileGuardThresholdMb().setConfigInt(THRESHOLD_CHOICES_MB[choice[0]]);
            if (onChanged != null) {
                onChanged.run();
            }
        });
        try {
            AlertDialog.Builder builder = new AlertDialog.Builder(owner.getParentActivity(), owner.getResourceProvider());
            builder.setTitle(LocaleController.getString(R.string.HihigramTransferThresholdTitle));
            builder.setItems(labels, (dialog, which) -> {
                choice[0] = which;
                request.finish(which >= 0 && which < THRESHOLD_CHOICES_MB.length);
            });
            builder.setNegativeButton(LocaleController.getString(R.string.Cancel), (dialog, which) -> request.finish(false));
            request.dialog = builder.create();
            request.show();
        } catch (RuntimeException e) {
            FileLog.e(e);
            request.finish(false);
        }
    }

    /** Message-based manual UI hook. Include all button/loading-state changes inside action. */
    public static void runManualDownload(BaseFragment fragment, MessageObject message, Runnable action) {
        int cacheType = message != null && message.shouldEncryptPhotoOrVideo() ? ImageLoader.CACHE_TYPE_ENCRYPTED : 0;
        runManualDownload(fragment, message != null ? message.currentAccount : -1,
                message != null ? message.getDocument() : null, message, cacheType, action);
    }

    /**
     * Explicit UI-only hook. A null fragment resolves LaunchActivity's active sheet/layer/right pane
     * or selected tab. If that UI has gone away, the action is dropped, never downloaded silently.
     * For asynchronous callers, call this method on the UI thread after revalidating the user action.
     */
    public static void runManualDownload(BaseFragment fragment, int account, TLRPC.Document document,
                                         Object parentObject, int cacheType, Runnable action) {
        requireUiThread();
        if (action == null) {
            return;
        }
        BaseFragment owner = fragment != null ? fragment : resolveOwner();
        if (!isActive(owner)) {
            return;
        }
        long ownerId = getOwnerId(account);
        if (ownerId <= 0 || owner.getCurrentAccount() != account) {
            return;
        }
        if (!NaConfig.INSTANCE.getLargeFileGuard().Bool() || document == null || document.size <= getThresholdBytes()) {
            action.run();
            return;
        }
        FileLoader loader = FileLoader.getInstance(account);
        String fileName = FileLoader.getAttachFileName(document);
        if (TextUtils.isEmpty(fileName)) {
            return;
        }
        if (isLocalDocument(loader, document, parentObject, cacheType, fileName) || loader.isLoadingFile(fileName)) {
            // A confirmed/automatic operation already exists: join it, do not interrupt its queue.
            action.run();
            return;
        }
        String key = account + ":" + ownerId + ":" + fileName;
        if (pending.containsKey(key) || hasVisibleDialog(owner)) {
            // Do not replace another modal UI, accumulate prompts, or retry on a timer.
            return;
        }
        Pending request = new Pending(key, account, ownerId, owner, action);
        pending.put(key, request);
        try {
            AlertDialog.Builder builder = new AlertDialog.Builder(owner.getParentActivity(), owner.getResourceProvider());
            builder.setTitle(LocaleController.getString(R.string.HihigramTransferLargeTitle));
            // No filename/chat contents in the dialog: no private metadata is copied into display text.
            builder.setMessage(LocaleController.formatString(R.string.HihigramTransferLargeMessage,
                    TransferFormat.bytes(document.size), getThresholdLabel()));
            builder.setPositiveButton(LocaleController.getString(R.string.HihigramTransferDownloadNow), (dialog, which) -> request.finish(true));
            builder.setNegativeButton(LocaleController.getString(R.string.Cancel), (dialog, which) -> request.finish(false));
            request.dialog = builder.create();
            request.show();
        } catch (RuntimeException e) {
            FileLog.e(e);
            request.finish(false);
        }
    }

    /** Convenience for a manual document button whose only action is the original loadFile call. */
    public static void downloadDocument(BaseFragment fragment, int account, TLRPC.Document document,
                                        Object parentObject, int priority, int cacheType) {
        requireUiThread();
        if (document == null || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            return;
        }
        // This API represents an explicit manual action. Never route background/streaming calls here.
        runManualDownload(fragment, account, document, parentObject, cacheType,
                () -> FileLoader.getInstance(account).loadFile(document, parentObject, priority, cacheType));
    }

    private static boolean isLocalDocument(FileLoader loader, TLRPC.Document document, Object parentObject,
                                           int cacheType, String fileName) {
        try {
            if (!TextUtils.isEmpty(document.localPath) && isCompleteLocalFile(loader, new File(document.localPath), document)) {
                return true;
            }
            if (parentObject instanceof MessageObject) {
                MessageObject message = (MessageObject) parentObject;
                TLRPC.Document messageDocument = message.getDocument();
                // Poll attachments and alternate video qualities can share a parent MessageObject.
                // Its attachPath is evidence only for that message's own document, not any sibling.
                if (messageDocument != null && fileName.equals(FileLoader.getAttachFileName(messageDocument))
                        && message.messageOwner != null && !TextUtils.isEmpty(message.messageOwner.attachPath)
                        && isCompleteLocalFile(loader, new File(message.messageOwner.attachPath), document)) {
                    return true;
                }
            }
            File cache = FileLoader.getDirectory(FileLoader.MEDIA_DIR_CACHE);
            if (cache != null && isCompleteLocalFile(loader,
                    new File(cache, fileName + (cacheType == ImageLoader.CACHE_TYPE_ENCRYPTED ? ".enc" : "")), document)) {
                return true;
            }
            if (cacheType == 1 || cacheType == ImageLoader.CACHE_TYPE_ENCRYPTED || document.key != null) {
                return false;
            }
            int type = MessageObject.isVoiceDocument(document) ? FileLoader.MEDIA_DIR_AUDIO
                    : MessageObject.isVideoDocument(document) ? FileLoader.MEDIA_DIR_VIDEO : FileLoader.MEDIA_DIR_DOCUMENT;
            // Use this account's database explicitly; selectedAccount may have changed in split UI.
            if (!MessageObject.isVoiceDocument(document) && !MessageObject.isRoundVideoDocument(document)) {
                String path = loader.getFileDatabase().getPath(document.id, document.dc_id, type, true);
                if (!TextUtils.isEmpty(path) && isCompleteLocalFile(loader, new File(path), document)) {
                    return true;
                }
            }
            File directory = FileLoader.getDirectory(type);
            return directory != null && isCompleteLocalFile(loader, new File(directory, fileName), document);
        } catch (RuntimeException e) {
            FileLog.e(e);
            // Failure to establish that a large file is local must not bypass confirmation.
            return false;
        }
    }

    private static boolean isCompleteLocalFile(FileLoader loader, File file, TLRPC.Document document) {
        if (!file.isFile()) {
            return false;
        }
        // Match FileLoadOperation's size validation: a truncated final file may be re-downloaded.
        if (document.size <= 0 || file.length() == document.size
                || "application/x-tgsticker".equals(document.mime_type)
                || "application/x-tgwallpattern".equals(document.mime_type)) {
            return true;
        }
        return loader.getFileDatabase().isLocallyCreated(file.toString());
    }

    private static BaseFragment resolveOwner() {
        LaunchActivity activity = LaunchActivity.instance;
        if (activity == null) {
            return null;
        }
        INavigationLayout layout;
        if (!activity.sheetFragmentsStack.isEmpty()) {
            layout = activity.sheetFragmentsStack.get(activity.sheetFragmentsStack.size() - 1);
        } else if (activity.getLayersActionBarLayout() != null
                && activity.getLayersActionBarLayout().getLastFragment() != null) {
            layout = activity.getLayersActionBarLayout();
        } else if (activity.getRightActionBarLayout() != null
                && activity.getRightActionBarLayout().getView().isShown()
                && activity.getRightActionBarLayout().getLastFragment() != null) {
            layout = activity.getRightActionBarLayout();
        } else {
            layout = activity.getActionBarLayout();
        }
        BaseFragment top = layout != null ? layout.getLastFragment() : null;
        // A covering pane that is hidden/paused/transitioning must fail isActive, not fall through
        // to an unrelated primary fragment. Mirror the shared gate's structural precedence.
        return top instanceof MainTabsActivity ? ((MainTabsActivity) top).getCurrentVisibleFragment() : top;
    }

    private static boolean isActive(BaseFragment fragment) {
        if (!LaunchActivity.isResumed || ApplicationLoader.mainInterfacePaused || !ApplicationLoader.isScreenOn
                || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter
                || !LaunchActivity.isHihigramActiveFragment(fragment)) {
            return false;
        }
        INavigationLayout layout = fragment.getParentLayout();
        // An AlertDialog owns focus while its positive callback runs; window focus is NOT required.
        return !fragment.isInPreviewMode() && !fragment.getInPassivePreviewMode()
                && !layout.isInPreviewMode() && !layout.isInPassivePreviewMode()
                && !layout.isPreviewOpenAnimationInProgress() && !hasCoveringDialog(fragment);
    }

    private static boolean hasVisibleDialog(BaseFragment fragment) {
        return fragment.getVisibleDialog() != null && fragment.getVisibleDialog().isShowing();
    }

    private static boolean hasCoveringDialog(BaseFragment fragment) {
        BaseFragment top = fragment.getParentLayout().getLastFragment();
        return top != null && top != fragment && hasVisibleDialog(top);
    }

    private static long getOwnerId(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            return 0;
        }
        UserConfig config = UserConfig.getInstance(account);
        return config.isClientActivated() ? config.getClientUserId() : 0;
    }

    private static boolean isCurrentOwner(BaseFragment fragment, int account, long ownerId) {
        return ownerId > 0 && fragment.getCurrentAccount() == account && getOwnerId(account) == ownerId;
    }

    private static void requireUiThread() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw new IllegalStateException("LargeDownloadGuard is for explicit manual UI actions only");
        }
    }

    private static final class Pending implements View.OnAttachStateChangeListener {
        final String key;
        final int account;
        final long ownerId;
        final WeakReference<BaseFragment> owner;
        final WeakReference<View> ownerView;
        Runnable action;
        AlertDialog dialog;
        boolean finished;

        Pending(String key, int account, long ownerId, BaseFragment owner, Runnable action) {
            this.key = key;
            this.account = account;
            this.ownerId = ownerId;
            this.owner = new WeakReference<>(owner);
            this.ownerView = new WeakReference<>(owner.getFragmentView());
            this.action = action;
        }

        void show() {
            BaseFragment fragment = owner.get();
            View view = ownerView.get();
            if (!isActive(fragment) || !isCurrentOwner(fragment, account, ownerId)
                    || view == null || fragment.getFragmentView() != view || hasVisibleDialog(fragment)) {
                finish(false);
                return;
            }
            view.addOnAttachStateChangeListener(this);
            if (fragment.showDialog(dialog, dismissed -> finish(false)) == null) {
                finish(false);
            }
        }

        @Override
        public void onViewAttachedToWindow(View view) {
        }

        @Override
        public void onViewDetachedFromWindow(View view) {
            view.removeOnAttachStateChangeListener(this);
            finish(false);
        }

        void finish(boolean approved) {
            if (finished) {
                return;
            }
            finished = true;
            if (key != null) {
                pending.remove(key, this);
            }
            BaseFragment fragment = owner.get();
            View view = ownerView.get();
            if (view != null) {
                view.removeOnAttachStateChangeListener(this);
            }
            AlertDialog shownDialog = dialog;
            dialog = null;
            // Release closures (which may reference a message/cell/activity) on every exit path.
            Runnable continuation = action;
            action = null;
            if (!approved && shownDialog != null && shownDialog.isShowing()) {
                shownDialog.dismiss();
            }
            if (approved && continuation != null && isActive(fragment)
                    && isCurrentOwner(fragment, account, ownerId)
                    && view != null && fragment.getFragmentView() == view
                    && shownDialog != null && fragment.getVisibleDialog() == shownDialog && shownDialog.isShowing()) {
                continuation.run();
            }
        }
    }
}
