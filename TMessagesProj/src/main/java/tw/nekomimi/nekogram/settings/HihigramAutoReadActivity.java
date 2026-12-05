package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;

import androidx.recyclerview.widget.RecyclerView;

import com.exteragram.messenger.preferences.BasePreferencesActivity;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.DialogsActivity;

import java.util.ArrayList;

import tw.nekomimi.nekogram.helpers.HihigramAutoRead;

/** Local, owner-scoped rules. Editing this screen never reads a chat or sends a message. */
public class HihigramAutoReadActivity extends BasePreferencesActivity implements NotificationCenter.NotificationCenterDelegate {
    private static final int DEFAULT = 1;
    private static final int ADD_CHAT = 2;
    private static final int RESET = 3;
    private static final int CHAT_RULE = 4;

    private final int rulesAccount;
    private final long ownerId;
    private boolean invalidated;
    private int peerLoadGeneration;
    private long pendingDialogId;
    private DialogsActivity picker;

    public HihigramAutoReadActivity() {
        this(UserConfig.selectedAccount);
    }

    public HihigramAutoReadActivity(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            throw new IllegalArgumentException("Invalid account");
        }
        setCurrentAccount(account);
        rulesAccount = account;
        ownerId = HihigramAutoRead.getOwnerId(account);
    }

    @Override
    public boolean onFragmentCreate() {
        if (!isOwnerSelected() || !super.onFragmentCreate()) {
            return false;
        }
        getNotificationCenter().addObserver(this, NotificationCenter.appDidLogout);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.activeAccountChanged);
        return true;
    }

    @Override
    public void onFragmentDestroy() {
        invalidated = true;
        pendingDialogId = 0;
        peerLoadGeneration++;
        getNotificationCenter().removeObserver(this, NotificationCenter.appDidLogout);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.activeAccountChanged);
        if (picker != null) {
            picker.setDelegate(null);
            picker = null;
        }
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.appDidLogout || id == NotificationCenter.activeAccountChanged
                || !isOwnerSelected()) {
            // Notifications may be delayed until after a switch back. Any account change expires
            // this screen and its callbacks, even if its original account is selected again.
            invalidated = true;
            pendingDialogId = 0;
            peerLoadGeneration++;
            if (picker != null) {
                picker.setDelegate(null);
            }
            if (getVisibleDialog() != null) {
                getVisibleDialog().dismiss();
            }
            refreshRows();
        }
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        View view = super.createView(context);
        listView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                updateHeaderTitle();
            }
        });
        updateHeaderTitle();
        return view;
    }

    private void updateHeaderTitle() {
        if (listView == null) {
            return;
        }
        CharSequence title = listView.layoutManager.findFirstVisibleItemPosition() <= 0 ? null : getTitle();
        if (simpleActionBar != null) {
            simpleActionBar.setTitle(title);
        } else if (actionBar != null) {
            actionBar.setTitle(title);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asTopView(getTitle(), getString(R.string.HihigramAutoReadAbout), "RestrictedEmoji", "📖"));
        if (!isOwnerSelected()) {
            items.add(UItem.asShadow(getString(R.string.HihigramAutoReadAccountChanged)));
            return;
        }
        items.add(UItem.asHeader(getString(R.string.HihigramAutoReadDefaultHeader)));
        items.add(UItem.asCheck(DEFAULT, getString(R.string.HihigramAutoReadDefault))
                .setChecked(HihigramAutoRead.isDefaultEnabled()));
        items.add(UItem.asShadow(getString(R.string.HihigramAutoReadDefaultAbout)));
        items.add(UItem.asHeader(getString(R.string.HihigramAutoReadRulesHeader)));
        items.add(UItem.asButton(ADD_CHAT, R.drawable.msg_add, getString(R.string.HihigramAutoReadChooseChat)).accent());
        ArrayList<Long> overrides = HihigramAutoRead.getDialogOverrides(rulesAccount, ownerId);
        for (long dialogId : overrides) {
            UItem item = UItem.asButton(CHAT_RULE, dialogTitle(dialogId),
                    modeTitle(HihigramAutoRead.getDialogMode(rulesAccount, ownerId, dialogId)));
            item.dialogId = dialogId;
            items.add(item);
        }
        if (overrides.isEmpty()) {
            items.add(UItem.asShadow(getString(R.string.HihigramAutoReadNoOverrides)));
        } else {
            items.add(UItem.asButton(RESET, getString(R.string.HihigramAutoReadReset)).red());
            items.add(UItem.asShadow(getString(R.string.HihigramAutoReadRulesAbout)));
        }
        items.add(UItem.asShadow(getString(R.string.HihigramAutoReadPrivacy)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (!canInteract()) {
            return;
        }
        if (item.id == DEFAULT) {
            HihigramAutoRead.setDefaultEnabled(rulesAccount, ownerId, !HihigramAutoRead.isDefaultEnabled());
            refreshRows();
        } else if (item.id == ADD_CHAT) {
            chooseChat();
        } else if (item.id == RESET) {
            showResetConfirmation();
        } else if (item.id == CHAT_RULE) {
            showRuleEditor(item.dialogId);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id != CHAT_RULE || !canInteract()) {
            return false;
        }
        showRuleEditor(item.dialogId);
        return true;
    }

    private void chooseChat() {
        Bundle args = new Bundle();
        args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_DEFAULT);
        args.putBoolean("onlySelect", true);
        args.putBoolean("canSelectTopics", false);
        args.putBoolean("allowSwitchAccount", false);
        args.putBoolean("allowGlobalSearch", false);
        args.putBoolean("checkCanWrite", false);
        // DEFAULT is single-select: unlike FORWARD/WIDGET it creates no compose/send controls.
        if (picker != null) {
            picker.setDelegate(null);
        }
        picker = new DialogsActivity(args);
        picker.setCurrentAccount(rulesAccount);
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
            if (!isOwnerSelected() || fragment != picker || fragment.getCurrentAccount() != rulesAccount) {
                // A stale picker must not close whichever fragment is now on top, either.
                return false;
            }
            if (fragment.isFinished || fragment.isPaused() || fragment.isRemovingFromStack()
                    || !fragment.isLastFragment() || fragment.getParentLayout().isTransitionAnimationInProgress()
                    || fragment.getParentLayout().isSwipeInProgress()
                    || fragment.getParentActivity() == null || fragment.getParentActivity().isFinishing()
                    || fragment.getParentActivity().isDestroyed()
                    || ApplicationLoader.mainInterfacePaused || !ApplicationLoader.isScreenOn
                    || SharedConfig.appLocked || SharedConfig.isWaitingForPasscodeEnter) {
                return false;
            }
            if (dids == null || dids.size() != 1) {
                return false;
            }
            MessagesStorage.TopicKey selected = dids.get(0);
            if (selected == null || selected.topicId != 0
                    || !HihigramAutoRead.isSupportedDialog(rulesAccount, selected.dialogId)) {
                fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                        .setTitle(getTitle())
                        .setMessage(getString(R.string.HihigramAutoReadUnsupported))
                        .setPositiveButton(getString(R.string.OK), null)
                        .create());
                return false;
            }
            // Selection alone does not create an override. The new editor starts at Inherit, and
            // only Save persists a choice. Open the editor after the picker transition completes.
            pendingDialogId = selected.dialogId;
            fragment.finishFragment();
            return true;
        });
        presentFragment(picker);
    }

    @Override
    public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        if (pendingDialogId != 0 && canInteract()) {
            long dialogId = pendingDialogId;
            pendingDialogId = 0;
            showRuleEditor(dialogId);
        }
    }

    private void showRuleEditor(long dialogId) {
        if (dialogId == 0 || !canInteract()) {
            return;
        }
        int[] modes = {HihigramAutoRead.MODE_INHERIT, HihigramAutoRead.MODE_NEVER, HihigramAutoRead.MODE_READ_ALL};
        int originalMode = HihigramAutoRead.getDialogMode(rulesAccount, ownerId, dialogId);
        int[] selectedMode = {originalMode};
        boolean supported = HihigramAutoRead.isSupportedDialog(rulesAccount, dialogId);
        LinearLayout choices = new LinearLayout(getParentActivity());
        choices.setOrientation(LinearLayout.VERTICAL);
        RadioColorCell[] cells = new RadioColorCell[modes.length];
        for (int i = 0; i < modes.length; i++) {
            final int mode = modes[i];
            RadioColorCell cell = cells[i] = new RadioColorCell(getParentActivity(), getResourceProvider());
            cell.setTextAndText2AndValue(modeTitle(mode), modeDescription(mode), originalMode == mode);
            cell.setPadding(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
            cell.setContentDescription(modeTitle(mode) + ". " + modeDescription(mode));
            if (mode == HihigramAutoRead.MODE_READ_ALL && !supported) {
                cell.setEnabled(false);
                cell.setAlpha(0.5f);
            }
            cell.setOnClickListener(v -> {
                if (!canInteract()) {
                    return;
                }
                selectedMode[0] = mode;
                for (int j = 0; j < cells.length; j++) {
                    cells[j].setChecked(modes[j] == mode, true);
                }
            });
            choices.addView(cell, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(dialogTitle(dialogId))
                .setMessage(getString(supported ? R.string.HihigramAutoReadEditorAbout : R.string.HihigramAutoReadUnsupported))
                .setView(choices)
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.Save), (dialog, which) -> {
                    if (!canInteract()) {
                        return;
                    }
                    HihigramAutoRead.setDialogMode(rulesAccount, ownerId, dialogId, selectedMode[0]);
                    refreshRows();
                });
        if (originalMode != HihigramAutoRead.MODE_INHERIT) {
            builder.setNeutralButton(getString(R.string.HihigramAutoReadRemoveRule), (dialog, which) -> {
                if (canInteract()) {
                    HihigramAutoRead.setDialogMode(rulesAccount, ownerId, dialogId, HihigramAutoRead.MODE_INHERIT);
                    refreshRows();
                }
            });
        }
        showDialog(builder.create());
    }

    private void showResetConfirmation() {
        AlertDialog confirmation = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(getString(R.string.HihigramAutoReadReset))
                .setMessage(getString(R.string.HihigramAutoReadResetConfirm))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.HihigramAutoReadReset), (dialog, which) -> {
                    if (canInteract()) {
                        HihigramAutoRead.resetDialogOverrides(rulesAccount, ownerId);
                        refreshRows();
                    }
                })
                .create();
        showDialog(confirmation);
        confirmation.redPositive();
    }

    private String modeTitle(int mode) {
        if (mode == HihigramAutoRead.MODE_NEVER) {
            return getString(R.string.HihigramAutoReadNever);
        }
        if (mode == HihigramAutoRead.MODE_READ_ALL) {
            return getString(R.string.HihigramAutoReadReadAll);
        }
        return getString(R.string.HihigramAutoReadInherit);
    }

    private String modeDescription(int mode) {
        if (mode == HihigramAutoRead.MODE_NEVER) {
            return getString(R.string.HihigramAutoReadNeverAbout);
        }
        if (mode == HihigramAutoRead.MODE_READ_ALL) {
            return getString(R.string.HihigramAutoReadReadAllAbout);
        }
        return getString(HihigramAutoRead.isDefaultEnabled()
                ? R.string.HihigramAutoReadInheritOn : R.string.HihigramAutoReadInheritOff);
    }

    private String dialogTitle(long dialogId) {
        MessagesController controller = getMessagesController();
        TLObject peer = dialogId > 0 ? controller.getUser(dialogId) : controller.getChat(-dialogId);
        String title = peer == null ? null : DialogObject.getDialogTitle(peer);
        return TextUtils.isEmpty(title)
                ? LocaleController.formatString(R.string.HihigramAutoReadUnknownChat, dialogId) : title;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isOwnerSelected()) {
            invalidated = true;
            pendingDialogId = 0;
        }
        refreshRows();
        loadMissingPeers();
    }

    /** Fetch names from local storage only. An old login's callback may not populate a new cache. */
    private void loadMissingPeers() {
        if (!isOwnerSelected()) {
            return;
        }
        ArrayList<Long> usersToLoad = new ArrayList<>();
        ArrayList<Long> chatsToLoad = new ArrayList<>();
        for (long dialogId : HihigramAutoRead.getDialogOverrides(rulesAccount, ownerId)) {
            if (dialogId > 0 && getMessagesController().getUser(dialogId) == null) {
                usersToLoad.add(dialogId);
            } else if (dialogId < 0 && getMessagesController().getChat(-dialogId) == null) {
                chatsToLoad.add(-dialogId);
            }
        }
        if (usersToLoad.isEmpty() && chatsToLoad.isEmpty()) {
            return;
        }
        final int generation = ++peerLoadGeneration;
        final MessagesStorage storage = getMessagesStorage();
        storage.getStorageQueue().postRunnable(() -> {
            if (!HihigramAutoRead.isCurrentOwner(rulesAccount, ownerId)) {
                return;
            }
            ArrayList<TLRPC.User> users = new ArrayList<>();
            ArrayList<TLRPC.Chat> chats = new ArrayList<>();
            try {
                if (!usersToLoad.isEmpty()) {
                    storage.getUsersInternal(usersToLoad, users);
                }
                if (!chatsToLoad.isEmpty()) {
                    storage.getChatsInternal(TextUtils.join(",", chatsToLoad), chats);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> {
                if (generation != peerLoadGeneration || !isOwnerSelected()) {
                    return;
                }
                getMessagesController().putUsers(users, true);
                getMessagesController().putChats(chats, true);
                refreshRows();
            });
        });
    }

    private boolean isOwnerSelected() {
        return !invalidated && !isFinished && getCurrentAccount() == rulesAccount
                && UserConfig.selectedAccount == rulesAccount
                && HihigramAutoRead.isCurrentOwner(rulesAccount, ownerId);
    }

    private boolean canInteract() {
        return isOwnerSelected() && !isPaused() && !isFinishing() && !isRemovingFromStack()
                && !inTransitionAnimation && isLastFragment()
                && !getParentLayout().isTransitionAnimationInProgress() && !getParentLayout().isSwipeInProgress()
                && getParentActivity() != null && !getParentActivity().isFinishing()
                && !getParentActivity().isDestroyed()
                && !ApplicationLoader.mainInterfacePaused && ApplicationLoader.isScreenOn
                && !SharedConfig.appLocked && !SharedConfig.isWaitingForPasscodeEnter;
    }

    private void refreshRows() {
        if (listView != null && listView.adapter != null && !isFinished) {
            listView.adapter.update(true);
        }
    }

    @Override
    public String getTitle() {
        return getString(R.string.HihigramAutoReadTitle);
    }
}
