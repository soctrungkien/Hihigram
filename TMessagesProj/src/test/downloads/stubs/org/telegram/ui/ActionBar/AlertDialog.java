package org.telegram.ui.ActionBar;

import android.content.DialogInterface;

// Click callbacks run before dismiss, as required for the guard's visible-dialog identity check.
// approve() intentionally allows a duplicate callback to exercise one-shot behavior.
public class AlertDialog implements DialogInterface {
    public boolean showing;
    public OnClickListener positive, negative, items;
    public OnDismissListener dismissed;

    public boolean isShowing() { return showing; }
    public void dismiss() {
        boolean wasShowing = showing;
        showing = false;
        if (wasShowing && dismissed != null) dismissed.onDismiss(this);
    }
    public void approve() { if (positive != null) positive.onClick(this, -1); dismiss(); }
    public void decline() { if (negative != null) negative.onClick(this, -2); dismiss(); }
    public void select(int index) { if (items != null) items.onClick(this, index); dismiss(); }

    public static class Builder {
        private final AlertDialog dialog = new AlertDialog();
        public Builder(android.app.Activity activity, Object resourceProvider) {}
        public Builder setTitle(CharSequence title) { return this; }
        public Builder setMessage(CharSequence message) { return this; }
        public Builder setItems(CharSequence[] labels, OnClickListener listener) { dialog.items = listener; return this; }
        public Builder setPositiveButton(CharSequence label, OnClickListener listener) { dialog.positive = listener; return this; }
        public Builder setNegativeButton(CharSequence label, OnClickListener listener) { dialog.negative = listener; return this; }
        public AlertDialog create() { return dialog; }
    }
}
