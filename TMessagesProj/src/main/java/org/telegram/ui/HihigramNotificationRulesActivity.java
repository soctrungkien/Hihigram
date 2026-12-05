package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.hihigram.HihigramNotificationRules;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;

/** Global default and local per-chat overrides; does not modify Telegram's server mute settings. */
public class HihigramNotificationRulesActivity extends BaseFragment {
    private static final int ENABLED = 1;
    private static final int DEFAULT_RULE = 2;
    private static final int KEYWORDS = 3;
    private static final int ADD_CHAT = 4;
    private static final int CHAT = 5;

    private HihigramNotificationRules rules;
    private UniversalRecyclerView listView;
    private long pendingChatRule;

    public HihigramNotificationRulesActivity() {
        this(UserConfig.selectedAccount);
    }

    public HihigramNotificationRulesActivity(int account) {
        setCurrentAccount(account);
    }

    @Override
    public boolean onFragmentCreate() {
        rules = HihigramNotificationRules.forAccount(currentAccount);
        return rules.isCurrentOwner() && super.onFragmentCreate();
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(getString(R.string.HihigramRulesTitle));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });
        FrameLayout contentView = new FrameLayout(context);
        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, null);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        listView.adapter.setApplyBackground(false);
        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        return fragmentView = contentView;
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (rules == null || !rules.isCurrentOwner()) {
            return;
        }
        items.add(UItem.asCheck(ENABLED, getString(R.string.HihigramRulesEnabled)).setChecked(rules.isEnabled()));
        items.add(UItem.asShadow(getString(R.string.HihigramRulesAbout)));
        items.add(UItem.asHeader(getString(R.string.HihigramRulesDefaultHeader)));
        items.add(UItem.asButton(DEFAULT_RULE, getString(R.string.HihigramRulesDefault), ruleLabel(rules.getDefaultRule())));
        items.add(UItem.asButton(KEYWORDS, getString(R.string.HihigramKeywordsTitle),
                LocaleController.formatString(R.string.HihigramKeywordsCount, rules.keywords().getKeywords().size())));
        items.add(UItem.asShadow(getString(R.string.HihigramRulesKeywordsAbout)));
        items.add(UItem.asHeader(getString(R.string.HihigramRulesChatOverrides)));
        items.add(UItem.asButton(ADD_CHAT, R.drawable.msg_add, getString(R.string.HihigramRulesAddChat)).accent());
        ArrayList<Long> overrides = rules.getChatOverrides();
        for (long dialogId : overrides) {
            UItem item = UItem.asButton(CHAT, dialogName(dialogId), ruleLabel(rules.getChatRule(dialogId)));
            item.dialogId = dialogId;
            items.add(item);
        }
        items.add(UItem.asShadow(getString(overrides.isEmpty()
                ? R.string.HihigramRulesNoOverrides : R.string.HihigramRulesInheritAbout)));
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (!checkOwner()) {
            return;
        }
        if (item.id == ENABLED) {
            rules.setEnabled(!rules.isEnabled());
            listView.adapter.update(true);
        } else if (item.id == DEFAULT_RULE) {
            showRuleChoice(0);
        } else if (item.id == KEYWORDS) {
            presentFragment(new HihigramKeywordRemindersActivity(currentAccount));
        } else if (item.id == ADD_CHAT) {
            selectChat();
        } else if (item.id == CHAT) {
            showRuleChoice(item.dialogId);
        }
    }

    private void selectChat() {
        Bundle args = new Bundle();
        args.putBoolean("onlySelect", true);
        args.putBoolean("checkCanWrite", false);
        args.putBoolean("canSelectTopics", false);
        args.putBoolean("allowSwitchAccount", false);
        args.putBoolean("allowGlobalSearch", false);
        // Archive sub-pickers in DialogsActivity otherwise use the globally selected account.
        DialogsActivity picker = new DialogsActivity(args) {
            @Override
            public boolean presentFragment(BaseFragment fragment, boolean removeLast) {
                fragment.setCurrentAccount(currentAccount);
                Bundle childArgs = fragment.getArguments();
                if (childArgs != null) {
                    childArgs.putBoolean("canSelectTopics", false);
                    childArgs.putBoolean("allowSwitchAccount", false);
                    childArgs.putBoolean("allowGlobalSearch", false);
                }
                return super.presentFragment(fragment, removeLast);
            }
        };
        picker.setCurrentAccount(currentAccount);
        picker.setDelegate((fragment, dids, message, param, notify, scheduleDate, scheduleRepeatPeriod, topicsFragment) -> {
            if (!checkOwner() || fragment.getCurrentAccount() != currentAccount || dids == null || dids.isEmpty()) {
                fragment.finishFragment();
                return true;
            }
            long dialogId = dids.get(0).dialogId;
            if (dialogId == 0 || dialogId == rules.getOwnerId() || DialogObject.isEncryptedDialog(dialogId)
                    || dialogId == UserObject.OAUTH || dialogId == UserObject.VERIFY || dialogId == 777000L) {
                fragment.showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setMessage(getString(R.string.HihigramRulesUnsupportedChat))
                        .setPositiveButton(getString(R.string.OK), null).create());
                return false;
            }
            pendingChatRule = dialogId;
            // Present the rule choice only after the picker close animation has finished.
            // Selecting a chat never sends, joins, or changes its mute state.
            fragment.finishFragment();
            return true;
        });
        presentFragment(picker);
    }

    private void showRuleChoice(long dialogId) {
        if (!checkOwner() || getParentActivity() == null) {
            return;
        }
        boolean perChat = dialogId != 0;
        String[] choices = new String[perChat ? 5 : 4];
        if (perChat) {
            choices[0] = getString(R.string.HihigramRuleInherit);
        }
        for (int rule = HihigramNotificationRules.ALL; rule <= HihigramNotificationRules.MENTIONS_OR_KEYWORDS; rule++) {
            choices[rule + (perChat ? 1 : 0)] = ruleLabel(rule);
        }
        int selected = perChat ? rules.getChatRule(dialogId) + 1 : rules.getDefaultRule();
        showDialog(AlertsCreator.createSingleChoiceDialog(getParentActivity(), choices,
                perChat ? dialogName(dialogId) : getString(R.string.HihigramRulesDefault), selected, (dialog, index) -> {
            if (!checkOwner()) {
                return;
            }
            if (perChat) {
                if (!rules.setChatRule(dialogId, index - 1)) {
                    showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                            .setMessage(LocaleController.formatString(R.string.HihigramRulesLimit, HihigramNotificationRules.MAX_CHAT_OVERRIDES))
                            .setPositiveButton(getString(R.string.OK), null).create());
                    return;
                }
            } else {
                rules.setDefaultRule(index);
            }
            listView.adapter.update(true);
        }));
    }

    private String dialogName(long dialogId) {
        String name = DialogObject.isEncryptedDialog(dialogId)
                ? getString(R.string.SecretChatName) : DialogObject.getName(currentAccount, dialogId);
        return TextUtils.isEmpty(name) ? LocaleController.formatString(R.string.HihigramRulesUnknownChat, dialogId) : name;
    }

    public static String ruleLabel(int rule) {
        switch (rule) {
            case HihigramNotificationRules.MENTIONS:
                return getString(R.string.HihigramRuleMentions);
            case HihigramNotificationRules.KEYWORDS:
                return getString(R.string.HihigramRuleKeywords);
            case HihigramNotificationRules.MENTIONS_OR_KEYWORDS:
                return getString(R.string.HihigramRuleMentionsOrKeywords);
            case HihigramNotificationRules.INHERIT:
                return getString(R.string.HihigramRuleInherit);
            default:
                return getString(R.string.HihigramRuleAll);
        }
    }

    private boolean checkOwner() {
        if (rules != null && rules.isCurrentOwner()) {
            return true;
        }
        finishFragment();
        return false;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (checkOwner() && listView != null) {
            listView.adapter.update(false);
        }
    }

    @Override
    public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        if (pendingChatRule != 0) {
            long dialogId = pendingChatRule;
            pendingChatRule = 0;
            showRuleChoice(dialogId);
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

    @Nullable
    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }
}
