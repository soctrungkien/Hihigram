package tw.nekomimi.nekogram.stickers;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LineProgressView;

/** Small dialog helpers shared by the Sticker Pack Manager screens. */
public final class StickerPackDialogs {

    private StickerPackDialogs() {
    }

    public static final class Progress {
        private final AlertDialog dialog;
        private final TextView textView;
        private final LineProgressView progressView;

        private Progress(AlertDialog dialog, TextView textView, LineProgressView progressView) {
            this.dialog = dialog;
            this.textView = textView;
            this.progressView = progressView;
        }

        public void setText(CharSequence text) {
            if (textView != null) {
                textView.setText(text);
            }
        }

        public void setProgress(int value, int max) {
            if (progressView != null) {
                progressView.setProgress(max <= 0 ? 0 : value / (float) max, true);
            }
        }

        public void dismiss() {
            try {
                dialog.dismiss();
            } catch (Exception ignore) {
            }
        }

        public boolean isShowing() {
            return dialog.isShowing();
        }
    }

    public static Progress showProgress(BaseFragment fragment, CharSequence text) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return null;
        }
        Context context = fragment.getParentActivity();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(22), AndroidUtilities.dp(10), AndroidUtilities.dp(22), AndroidUtilities.dp(12));

        TextView textView = new TextView(context);
        textView.setText(text);
        textView.setTextSize(15);
        textView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, fragment.getResourceProvider()));
        box.addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        LineProgressView progressView = new LineProgressView(context);
        progressView.setProgressColor(Theme.getColor(Theme.key_dialogLineProgress, fragment.getResourceProvider()));
        progressView.setBackColor(Theme.getColor(Theme.key_dialogLineProgressBackground, fragment.getResourceProvider()));
        box.addView(progressView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 4, Gravity.LEFT, 0, 14, 0, 2));

        AlertDialog dialog = new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setView(box)
                .setNegativeButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Cancel), null)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        progressView.setProgress(0, false);
        fragment.showDialog(dialog);
        return new Progress(dialog, textView, progressView);
    }

    public static void showTextInput(BaseFragment fragment, CharSequence title, CharSequence hint, String initial,
                                     Utilities.Callback<String> onDone) {
        showTextInput(fragment, title, hint, null, initial, onDone);
    }

    /**
     * Input dialog matching the plugin settings popup: the row title is the dialog title,
     * the subtext is shown above the field and the current value is pre-filled.
     */
    public static void showTextInput(BaseFragment fragment, CharSequence title, CharSequence hint, CharSequence subtext,
                                     String initial, Utilities.Callback<String> onDone) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        Context context = fragment.getParentActivity();
        Theme.ResourcesProvider resourcesProvider = fragment.getResourceProvider();

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);

        if (!TextUtils.isEmpty(subtext)) {
            TextView textView = new TextView(context);
            textView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
            textView.setTextSize(16);
            textView.setText(subtext);
            layout.addView(textView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24, 5, 24, 12));
        }

        EditTextBoldCursor editText = new EditTextBoldCursor(context);
        editText.lineYFix = true;
        editText.setTextSize(18);
        editText.setText(initial == null ? "" : initial);
        editText.setHintText(hint);
        editText.setSingleLine(true);
        editText.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        editText.setHintColor(Theme.getColor(Theme.key_groupcreate_hintText, resourcesProvider));
        editText.setFocusable(true);
        editText.setInputType(InputType.TYPE_CLASS_TEXT);
        editText.setImeOptions(EditorInfo.IME_ACTION_DONE);
        editText.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourcesProvider));
        editText.setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, resourcesProvider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourcesProvider),
                Theme.getColor(Theme.key_text_RedRegular, resourcesProvider));
        editText.setBackgroundDrawable(null);
        editText.setPadding(0, AndroidUtilities.dp(6), 0, AndroidUtilities.dp(6));
        layout.addView(editText, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24, 0, 24, 10));

        AlertDialog.Builder builder = new AlertDialog.Builder(context, resourcesProvider)
                .setTitle(title)
                .setView(layout)
                .setPositiveButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Done), null)
                .setNegativeButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Cancel), null);
        builder.makeCustomMaxHeight();
        builder.setWidth(AndroidUtilities.dp(292));
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
                String value = editText.getText().toString().trim();
                dialog.dismiss();
                AndroidUtilities.hideKeyboard(editText);
                if (onDone != null) {
                    onDone.run(value);
                }
            });
            editText.requestFocus();
            editText.setSelection(editText.length());
            AndroidUtilities.showKeyboard(editText);
        });
        dialog.setOnDismissListener(d -> AndroidUtilities.hideKeyboard(editText));
        fragment.showDialog(dialog);
    }

    public static void showItems(BaseFragment fragment, CharSequence title, CharSequence[] items,
                                 Utilities.Callback<Integer> onSelected) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider());
        if (!TextUtils.isEmpty(title)) {
            builder.setTitle(title);
        }
        builder.setItems(items, (dialog, which) -> {
            dialog.dismiss();
            if (onSelected != null) {
                onSelected.run(which);
            }
        });
        builder.setNegativeButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Cancel), null);
        fragment.showDialog(builder.create());
    }

    /**
     * Selector dialog matching the plugin settings popup: a titled radio list in which the
     * current selection is marked, plus a Cancel button.
     */
    public static void showItems(BaseFragment fragment, CharSequence title, CharSequence[] items, int selected,
                                 Utilities.Callback<Integer> onSelected) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        Context context = fragment.getParentActivity();
        Theme.ResourcesProvider resourcesProvider = fragment.getResourceProvider();
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        AlertDialog[] dialogRef = new AlertDialog[1];
        for (int i = 0; i < items.length; i++) {
            final int index = i;
            RadioColorCell cell = new RadioColorCell(context, resourcesProvider);
            cell.setPadding(dp(4), 0, dp(4), 0);
            cell.setCheckColor(
                    Theme.getColor(Theme.key_radioBackground, resourcesProvider),
                    Theme.getColor(Theme.key_dialogRadioBackgroundChecked, resourcesProvider));
            cell.setTextAndValue(items[i], selected == i);
            cell.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, resourcesProvider), 2));
            layout.addView(cell);
            cell.setOnClickListener(v -> {
                if (dialogRef[0] != null) {
                    dialogRef[0].dismiss();
                }
                if (onSelected != null) {
                    onSelected.run(index);
                }
            });
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(context, resourcesProvider);
        if (!TextUtils.isEmpty(title)) {
            builder.setTitle(title);
        }
        builder.setView(layout);
        builder.setNegativeButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Cancel), null);
        dialogRef[0] = builder.create();
        fragment.showDialog(dialogRef[0]);
    }

    public static void showConfirm(BaseFragment fragment, CharSequence title, CharSequence message,
                                   CharSequence positive, boolean red, Runnable onConfirm) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(positive, (dialog, which) -> {
                    dialog.dismiss();
                    if (onConfirm != null) {
                        onConfirm.run();
                    }
                })
                .setNegativeButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Cancel), null);
        AlertDialog dialog = builder.create();
        fragment.showDialog(dialog);
        if (red) {
            TextView button = (TextView) dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE);
            if (button != null) {
                button.setTextColor(Theme.getColor(Theme.key_text_RedBold, fragment.getResourceProvider()));
            }
        }
    }

    public static EditText createField(Context context, BaseFragment fragment, CharSequence hint, String initial) {
        EditText editText = new EditText(context);
        editText.setText(initial == null ? "" : initial);
        editText.setHint(hint);
        editText.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, fragment.getResourceProvider()));
        editText.setHintTextColor(Theme.getColor(Theme.key_dialogTextHint, fragment.getResourceProvider()));
        editText.setSingleLine(true);
        editText.setPadding(AndroidUtilities.dp(20), 0, AndroidUtilities.dp(20), 0);
        return editText;
    }

    public static int dp(float value) {
        return AndroidUtilities.dp(value);
    }

    public static String errorText(String code) {
        if (TextUtils.isEmpty(code) || "unknown".equals(code)) {
            return org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.UnknownError);
        }
        if ("upload failed".equals(code)) {
            return org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.HihigramStickerUploadFailed);
        }
        if ("empty".equals(code)) {
            return org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.HihigramStickerUnsupportedFile);
        }
        return code;
    }
}
