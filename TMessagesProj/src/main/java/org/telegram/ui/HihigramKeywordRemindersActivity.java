package org.telegram.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.HihigramNotificationRules;
import org.telegram.messenger.hihigram.KeywordReminders;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Cells.EditTextCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;

/** Edits the shared keyword list used by local rules and optional notification labels. */
public class HihigramKeywordRemindersActivity extends BaseFragment {
    private static final int ENABLED = 1;
    private static final int SAVE = 2;

    private HihigramNotificationRules rules;
    private KeywordReminders keywords;
    private UniversalRecyclerView listView;
    private EditTextCell keywordEdit;
    private String initialText;
    private boolean initialEnabled;
    private boolean enabled;

    public HihigramKeywordRemindersActivity() {
        this(UserConfig.selectedAccount);
    }

    public HihigramKeywordRemindersActivity(int account) {
        setCurrentAccount(account);
    }

    @Override
    public boolean onFragmentCreate() {
        rules = HihigramNotificationRules.forAccount(currentAccount);
        keywords = rules.keywords();
        initialText = keywords.getKeywordsText();
        initialEnabled = enabled = keywords.isEnabled();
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
        simpleActionBar.setTitle(getString(R.string.HihigramKeywordsTitle));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    if (onBackPressed(true)) {
                        finishFragment();
                    }
                } else if (id == SAVE) {
                    save();
                }
            }
        });
        simpleActionBar.createMenu().addItemWithWidth(SAVE, R.drawable.ic_ab_done,
                AndroidUtilities.dp(56), getString(R.string.Save));

        // Keep a draft across a view recreation; nothing is saved until Save is pressed.
        String draft = keywordEdit == null ? initialText : keywordEdit.getText().toString();
        keywordEdit = new EditTextCell(context, getString(R.string.HihigramKeywordsHint), true, false,
                KeywordReminders.MAX_INPUT_LENGTH, getResourceProvider());
        keywordEdit.editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        keywordEdit.editText.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        keywordEdit.editText.setFilters(new InputFilter[]{new InputFilter.LengthFilter(KeywordReminders.MAX_INPUT_LENGTH)});
        keywordEdit.editText.setMinLines(6);
        keywordEdit.editText.setMaxLines(12);
        keywordEdit.editText.setContentDescription(getString(R.string.HihigramKeywordsEditor));
        keywordEdit.setShowLimitWhenNear(512);
        keywordEdit.setText(draft);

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
        items.add(UItem.asCheck(ENABLED, getString(R.string.HihigramKeywordsEnabled)).setChecked(enabled));
        items.add(UItem.asShadow(getString(R.string.HihigramKeywordsAbout)));
        items.add(UItem.asHeader(getString(R.string.HihigramKeywordsEditor)));
        items.add(UItem.asCustom(keywordEdit));
        items.add(UItem.asShadow(LocaleController.formatString(R.string.HihigramKeywordsLimits,
                KeywordReminders.MAX_KEYWORDS, KeywordReminders.MAX_KEYWORD_LENGTH, KeywordReminders.MAX_INPUT_LENGTH)));
        items.add(UItem.asButton(SAVE, R.drawable.ic_ab_done, getString(R.string.Save)).accent());
        items.add(UItem.asShadow(getString(R.string.HihigramKeywordsPrivacy)));
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (!checkOwner()) {
            return;
        }
        if (item.id == ENABLED) {
            enabled = !enabled;
            listView.adapter.update(true);
        } else if (item.id == SAVE) {
            save();
        }
    }

    private void save() {
        if (!checkOwner() || keywordEdit == null) {
            return;
        }
        if (!keywords.setKeywords(keywordEdit.getText())) {
            keywordEdit.editText.setError(LocaleController.formatString(R.string.HihigramKeywordsInvalid,
                    KeywordReminders.MAX_KEYWORDS, KeywordReminders.MAX_KEYWORD_LENGTH));
            keywordEdit.editText.requestFocus();
            AndroidUtilities.shakeViewSpring(keywordEdit);
            return;
        }
        keywords.setEnabled(enabled);
        AndroidUtilities.hideKeyboard(keywordEdit.editText);
        finishFragment();
    }

    private boolean hasChanges() {
        return enabled != initialEnabled || keywordEdit != null && !TextUtils.equals(keywordEdit.getText(), initialText);
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        if (rules != null && !rules.isCurrentOwner()) {
            return true;
        }
        if (hasChanges()) {
            if (invoked && getParentActivity() != null) {
                showDialog(new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setTitle(getString(R.string.UnsavedChanges))
                        .setMessage(getString(R.string.HihigramKeywordsUnsaved))
                        .setPositiveButton(getString(R.string.Save), (dialog, which) -> save())
                        .setNegativeButton(getString(R.string.PassportDiscard), (dialog, which) -> finishFragment())
                        .setNeutralButton(getString(R.string.Cancel), null).create());
            }
            return false;
        }
        return super.onBackPressed(invoked);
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
        checkOwner();
    }

    @Override
    public boolean canBeginSlide() {
        return !hasChanges() && super.canBeginSlide();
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
