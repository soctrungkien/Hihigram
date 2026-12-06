package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.content.DialogInterface;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.LocalStarsBalance;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

/** Opt-in cosmetic Stars for one logged-in user. No real balance or payment state is changed. */
public class HihigramLocalStarsActivity extends BaseNekoSettingsActivity implements NotificationCenter.NotificationCenterDelegate {
    private static final int INFO = 0;
    private static final int ENABLED = 1;
    private static final int AMOUNT = 2;
    private static final int FOOTER = 3;

    private final LocalStarsBalance localStars;
    private final Runnable displayChanged = this::refreshRows;

    public HihigramLocalStarsActivity() {
        this(UserConfig.selectedAccount);
    }

    public HihigramLocalStarsActivity(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            throw new IllegalArgumentException("Invalid account");
        }
        setCurrentAccount(account);
        localStars = LocalStarsBalance.forAccount(account);
    }

    private boolean isOwnerSelected() {
        return !isFinished && getCurrentAccount() == localStars.getAccount() && localStars.isCurrentOwner();
    }

    private boolean canInteract() {
        return isOwnerSelected() && !isPaused() && !isFinishing() && !isRemovingFromStack()
                && !inTransitionAnimation && isLastFragment() && getParentLayout() != null
                && !getParentLayout().isTransitionAnimationInProgress() && !getParentLayout().isSwipeInProgress()
                && getParentActivity() != null && !getParentActivity().isFinishing() && !getParentActivity().isDestroyed()
                && !ApplicationLoader.mainInterfacePaused && ApplicationLoader.isScreenOn
                && !SharedConfig.appLocked && !SharedConfig.isWaitingForPasscodeEnter;
    }

    @Override
    public boolean onFragmentCreate() {
        if (!isOwnerSelected() || !super.onFragmentCreate()) {
            return false;
        }
        getNotificationCenter().addWeakObserver(this, NotificationCenter.appDidLogout);
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.activeAccountChanged);
        localStars.addListener(displayChanged);
        return true;
    }

    @Override
    public void onFragmentDestroy() {
        getNotificationCenter().removeObserver(this, NotificationCenter.appDidLogout);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.activeAccountChanged);
        localStars.removeListener(displayChanged);
        localStars.invalidate();
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.appDidLogout || id == NotificationCenter.activeAccountChanged) {
            // Expire the editor even if a delayed switch notification arrives after switching back.
            localStars.invalidate();
            dismissCurrentDialog();
            refreshRows();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isOwnerSelected()) {
            localStars.invalidate();
            dismissCurrentDialog();
        }
        refreshRows();
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.HihigramLocalStarsTitle);
    }

    @Override
    protected void updateRows() {
        super.updateRows();
        rowCount = isOwnerSelected() ? FOOTER + 1 : 1;
    }

    private void refreshRows() {
        if (listAdapter != null && !isFinished) {
            updateRows();
            listAdapter.notifyDataSetChanged();
        }
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        if (!canInteract()) {
            return;
        }
        if (position == ENABLED) {
            if (localStars.setEnabled(!localStars.isEnabled())) {
                refreshRows();
            } else {
                showAmountEditor();
            }
        } else if (position == AMOUNT) {
            showAmountEditor();
        }
    }

    private void showAmountEditor() {
        if (!canInteract()) {
            return;
        }
        Context context = getParentActivity();
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(24), dp(4), dp(24), dp(8));

        EditTextBoldCursor input = new EditTextBoldCursor(context);
        input.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        input.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        input.setHintTextColor(getThemedColor(Theme.key_windowBackgroundWhiteHintText));
        input.setCursorColor(getThemedColor(Theme.key_dialogTextBlack));
        input.setLineColors(getThemedColor(Theme.key_windowBackgroundWhiteInputField),
                getThemedColor(Theme.key_windowBackgroundWhiteInputFieldActivated), getThemedColor(Theme.key_text_RedRegular));
        input.setSingleLine(true);
        input.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        // Request a numeric keyboard without silently stripping invalid characters from pasted text.
        input.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(LocalStarsBalance.MAX_INPUT_LENGTH)});
        input.setHint(getString(R.string.HihigramLocalStarsAmount));
        input.setContentDescription(getString(R.string.HihigramLocalStarsAmount));
        input.setText(localStars.getAmountText());
        input.setSelection(input.length());
        container.addView(input, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48));

        TextView help = new TextView(context);
        help.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        help.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText2));
        help.setText(getString(R.string.HihigramLocalStarsAmountHelp));
        container.addView(help, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));

        TextView error = new TextView(context);
        error.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        error.setTextColor(getThemedColor(Theme.key_text_RedRegular));
        error.setText(getString(R.string.HihigramLocalStarsInvalidAmount));
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        error.setVisibility(View.GONE);
        container.addView(error, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 8, 0, 0));

        AlertDialog dialog = new AlertDialog.Builder(context, getResourceProvider())
                .setTitle(getString(R.string.HihigramLocalStarsAmount))
                .setView(container)
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.Save), null)
                .create();
        Runnable save = () -> {
            if (!canInteract()) {
                dialog.dismiss();
                return;
            }
            if (!localStars.setAmount(input.getText())) {
                error.setVisibility(View.VISIBLE);
                input.requestFocus();
                return;
            }
            AndroidUtilities.hideKeyboard(input);
            dialog.dismiss();
            refreshRows();
        };
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                error.setVisibility(View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        input.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                save.run();
                return true;
            }
            return false;
        });
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(view -> save.run());
            if (isOwnerSelected()) {
                input.requestFocus();
                AndroidUtilities.showKeyboard(input);
            }
        });
        dialog.setFocusable(true);
        showDialog(dialog, ignored -> AndroidUtilities.hideKeyboard(input));
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    private class ListAdapter extends BaseListAdapter {
        ListAdapter(Context context) {
            super(context);
        }

        @Override
        public int getItemViewType(int position) {
            if (position == ENABLED) {
                return TYPE_CHECK;
            }
            return position == AMOUNT ? TYPE_DETAIL_SETTINGS : TYPE_INFO_PRIVACY;
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position, boolean partial) {
            if (position == INFO || position == FOOTER) {
                int text = !isOwnerSelected() ? R.string.HihigramLocalStarsAccountChanged
                        : position == INFO ? R.string.HihigramLocalStarsInfo : R.string.HihigramLocalStarsFooter;
                ((TextInfoPrivacyCell) holder.itemView).setText(getString(text));
            } else if (position == ENABLED) {
                ((TextCheckCell) holder.itemView).setTextAndValueAndCheck(getString(R.string.HihigramLocalStarsEnable),
                        getString(R.string.HihigramLocalStarsEnableInfo), localStars.isEnabled(), true, true);
            } else if (position == AMOUNT) {
                TextDetailSettingsCell cell = (TextDetailSettingsCell) holder.itemView;
                cell.setMultilineDetail(true);
                cell.setTextAndValue(getString(R.string.HihigramLocalStarsAmount), localStars.getAmountText(), false);
            }
        }
    }
}
