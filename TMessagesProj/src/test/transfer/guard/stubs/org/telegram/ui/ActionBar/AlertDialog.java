package org.telegram.ui.ActionBar;
import android.content.DialogInterface;
public class AlertDialog implements DialogInterface {
public boolean showing;
public OnClickListener positive, negative, items;
public OnDismissListener dismissed;
public boolean isShowing() { return showing; }
public void dismiss() { boolean was = showing; showing = false; if (was && dismissed != null) dismissed.onDismiss(this); }
public void approve() { if (positive != null) positive.onClick(this, -1); dismiss(); }
public void decline() { if (negative != null) negative.onClick(this, -2); dismiss(); }
public void select(int i) { if (items != null) items.onClick(this, i); dismiss(); }
public static class Builder {
private final AlertDialog dialog = new AlertDialog();
public Builder(android.app.Activity activity, Object resourceProvider) {}
public Builder setTitle(CharSequence title) { return this; }
public Builder setMessage(CharSequence message) { return this; }
public Builder setItems(CharSequence[] labels, OnClickListener l) { dialog.items = l; return this; }
public Builder setPositiveButton(CharSequence label, OnClickListener l) { dialog.positive = l; return this; }
public Builder setNegativeButton(CharSequence label, OnClickListener l) { dialog.negative = l; return this; }
public AlertDialog create() { return dialog; }
}
}
