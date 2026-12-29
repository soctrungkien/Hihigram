package org.telegram.ui.hihigram;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.hihigram.HihigramBiometricGate;
import org.telegram.messenger.hihigram.HihigramPrivacyCenter;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** P1-11 unified inbox across every logged-in account. */
public class HihigramUnifiedInboxActivity extends BaseFragment {
    private static final int TOGGLE_UNREAD = 900001;
    private static final int OPEN_CHAT_BASE = 1;

    private static final class Entry {
        int account;
        long dialogId;
        String title;
        int unread;
        int date;
    }

    private final List<Entry> entries = new ArrayList<>();
    private boolean unreadOnly;
    private UniversalRecyclerView listView;

    @Override
    public boolean onFragmentCreate() {
        collectEntries();
        return super.onFragmentCreate();
    }

    private void collectEntries() {
        entries.clear();
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            UserConfig config = UserConfig.getInstance(account);
            if (config == null || !config.isClientActivated()) {
                continue;
            }
            ArrayList<TLRPC.Dialog> dialogs;
            try {
                dialogs = MessagesController.getInstance(account).getDialogs(0);
            } catch (Exception e) {
                continue;
            }
            if (dialogs == null) {
                continue;
            }
            for (int i = 0, size = dialogs.size(); i < size; i++) {
                TLRPC.Dialog dialog = dialogs.get(i);
                if (dialog == null || DialogObject.isFolderDialogId(dialog.id)) {
                    continue;
                }
                if (HihigramPrivacyCenter.isHiddenChat(account, dialog.id)) {
                    continue;
                }
                Entry entry = new Entry();
                entry.account = account;
                entry.dialogId = dialog.id;
                entry.title = DialogObject.getName(account, dialog.id);
                if (TextUtils.isEmpty(entry.title)) {
                    entry.title = "\u2022 " + dialog.id;
                }
                entry.unread = Math.max(0, dialog.unread_count);
                entry.date = dialog.last_message_date;
                entries.add(entry);
            }
        }
        Collections.sort(entries, (a, b) -> Integer.compare(b.date, a.date));
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(LocaleController.getString(R.string.HihigramInboxTitle));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });
        FrameLayout contentView = new FrameLayout(context);
        contentView.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, null);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        listView.adapter.setApplyBackground(false);
        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        fragmentView = contentView;
        return fragmentView;
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asButton(TOGGLE_UNREAD,
                LocaleController.getString(unreadOnly ? R.string.HihigramInboxShowAll : R.string.HihigramInboxShowUnread),
                LocaleController.getString(R.string.HihigramInboxFilterAbout)));
        items.add(UItem.asHeader(LocaleController.formatString(R.string.HihigramInboxCount, entries.size())));
        int shown = 0;
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (unreadOnly && entry.unread <= 0) {
                continue;
            }
            String accountLabel = accountLabel(entry.account);
            String secondLine = entry.unread > 0
                    ? LocaleController.formatString(R.string.HihigramInboxUnread, entry.unread)
                    : LocaleController.formatDateChat(entry.date);
            String subtitle = LocaleController.formatString(R.string.HihigramInboxSubtitle, accountLabel, secondLine);
            UItem item = UItem.asButton(OPEN_CHAT_BASE + i, entry.title, subtitle);
            item.iconResId = R.drawable.msg_discussion;
            item.dialogId = entry.dialogId;
            item.intValue = entry.account;
            items.add(item);
            shown++;
        }
        if (shown == 0) {
            items.add(UItem.asShadow(LocaleController.getString(R.string.HihigramInboxEmpty)));
        }
    }

    private String accountLabel(int account) {
        try {
            TLRPC.User user = UserConfig.getInstance(account).getCurrentUser();
            String name = user == null ? null : UserObject.getUserName(user);
            if (!TextUtils.isEmpty(name)) {
                return name;
            }
        } catch (Throwable ignored) {
        }
        return LocaleController.formatString(R.string.HihigramInboxAccount, account + 1);
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == TOGGLE_UNREAD) {
            unreadOnly = !unreadOnly;
            if (listView != null) {
                listView.adapter.update(true);
            }
            return;
        }
        int index = item.id - OPEN_CHAT_BASE;
        if (index < 0 || index >= entries.size()) {
            return;
        }
        final Entry entry = entries.get(index);
        if (entry.account != item.intValue || entry.dialogId != item.dialogId) {
            return;
        }
        if (HihigramBiometricGate.shouldGateChat(entry.account, entry.dialogId)) {
            HihigramBiometricGate.prompt(getParentActivity(),
                    LocaleController.getString(R.string.HihigramBiometricGateTitle),
                    LocaleController.getString(R.string.HihigramBiometricGateChatSubtitle),
                    () -> openEntry(entry));
            return;
        }
        openEntry(entry);
    }

    private void openEntry(Entry entry) {
        if (getParentActivity() == null || isFinished) {
            return;
        }
        Bundle args = new Bundle();
        long dialogId = entry.dialogId;
        if (DialogObject.isEncryptedDialog(dialogId)) {
            args.putInt("enc_id", DialogObject.getEncryptedChatId(dialogId));
        } else if (DialogObject.isUserDialog(dialogId)) {
            args.putLong("user_id", dialogId);
        } else {
            args.putLong("chat_id", -dialogId);
        }
        ChatActivity chat = new ChatActivity(args);
        chat.setCurrentAccount(entry.account);
        LaunchActivity launchActivity = LaunchActivity.instance;
        if (launchActivity != null && UserConfig.selectedAccount != entry.account) {
            launchActivity.switchToAccount(entry.account, true);
            launchActivity.presentFragment(chat, false, true);
            return;
        }
        if (launchActivity != null) {
            launchActivity.presentFragment(chat);
            return;
        }
        presentFragment(chat);
    }

    @Override
    public void onResume() {
        super.onResume();
        collectEntries();
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        if (listView != null) {
            listView.setPadding(left, listView.getPaddingTop(), right, listView.getPaddingBottom());
            listView.setClipToPadding(false);
        }
    }

    @Override
    protected org.telegram.ui.Components.RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }
}
