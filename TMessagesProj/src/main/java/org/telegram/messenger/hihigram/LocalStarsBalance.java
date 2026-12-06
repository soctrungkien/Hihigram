package org.telegram.messenger.hihigram;

import android.content.SharedPreferences;

import org.telegram.messenger.UserConfig;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.regex.Pattern;

/**
 * An owner-bound, display-only preference. This deliberately exposes text, not a StarsAmount or a
 * balance provider: payment, gift, reaction and paid-message code must never consume this value.
 * Callers must keep the local-only label visible whenever they display getEnabledDisplayText().
 */
public final class LocalStarsBalance {
    public static final int MAX_INPUT_LENGTH = 64;
    public static final int MAX_DECIMAL_PLACES = 9;
    public static final String MAX_AMOUNT = "9999999999";

    private static final BigDecimal MAX_VALUE = new BigDecimal(MAX_AMOUNT);
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("[0-9]{1,10}(?:\\.[0-9]{1,9})?");

    private final int account;
    private final long ownerId;
    private final int loginTime;
    private final SharedPreferences preferences;
    private final String enabledKey;
    private final String amountKey;
    private final ArrayList<Runnable> listeners = new ArrayList<>();
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener;
    private boolean invalidated;

    private LocalStarsBalance(int account) {
        this.account = account;
        UserConfig config = UserConfig.getInstance(account);
        ownerId = config.getClientUserId();
        loginTime = config.loginTime;
        // These account-local preferences are cleared by UserConfig.clearConfig() on logout.
        // UID keys additionally prevent a recycled account slot from inheriting another owner.
        preferences = config.getPreferences();
        String prefix = "hihigram_local_stars_" + ownerId + "_";
        enabledKey = prefix + "enabled";
        amountKey = prefix + "amount";
        preferenceListener = (prefs, key) -> {
            if (key == null || enabledKey.equals(key) || amountKey.equals(key) || !isCurrentOwner()) {
                notifyDisplayChanged();
            }
        };
    }

    /** A fresh handle is pinned to this login; it never follows selectedAccount automatically. */
    public static LocalStarsBalance forAccount(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            throw new IllegalArgumentException("Invalid account");
        }
        return new LocalStarsBalance(account);
    }

    public int getAccount() {
        return account;
    }

    public boolean isCurrentOwner() {
        UserConfig config = UserConfig.getInstance(account);
        return !invalidated && ownerId != 0 && UserConfig.selectedAccount == account
                && config.isClientActivated() && config.getClientUserId() == ownerId
                && config.loginTime == loginTime;
    }

    /** Expire callbacks from a screen that has observed an account switch or logout. */
    public void invalidate() {
        if (!invalidated) {
            invalidated = true;
            notifyDisplayChanged();
        }
    }

    public boolean isEnabled() {
        return getEnabledDisplayText() != null;
    }

    /** Null means use the REAL balance. Invalid/corrupted stored amounts also fail closed. */
    public String getEnabledDisplayText() {
        if (!isCurrentOwner()) {
            return null;
        }
        try {
            return preferences.getBoolean(enabledKey, false) ? readAmount() : null;
        } catch (ClassCastException ignored) {
            return null;
        }
    }

    /** Exact canonical decimal for the settings editor, including all nonzero nano digits. */
    public String getAmountText() {
        String amount = isCurrentOwner() ? readAmount() : null;
        return amount == null ? "0" : amount;
    }

    public boolean setEnabled(boolean enabled) {
        if (!isCurrentOwner() || (enabled && readAmount() == null)) {
            return false;
        }
        preferences.edit().putBoolean(enabledKey, enabled).apply();
        return true;
    }

    /** Saving an amount never enables the feature; opt-in is a separate explicit action. */
    public boolean setAmount(CharSequence input) {
        String amount = normalizeAmount(input);
        if (amount == null || !isCurrentOwner()) {
            return false;
        }
        // Preserve a valid opt-in, but never revive a malformed/disabled preference by saving.
        boolean wasEnabled = isEnabled();
        preferences.edit().putString(amountKey, amount).putBoolean(enabledKey, wasEnabled).apply();
        return true;
    }

    /**
     * No floating-point conversion, exponent, sign, grouping, NaN or Infinity is accepted.
     * The cap applies to the whole decimal value, not just its integer part.
     */
    public static String normalizeAmount(CharSequence input) {
        if (input == null || input.length() > MAX_INPUT_LENGTH) {
            return null;
        }
        String text = input.toString().trim();
        if (!AMOUNT_PATTERN.matcher(text).matches()) {
            return null;
        }
        try {
            BigDecimal amount = new BigDecimal(text);
            if (amount.signum() < 0 || amount.scale() > MAX_DECIMAL_PLACES || amount.compareTo(MAX_VALUE) > 0) {
                return null;
            }
            return amount.stripTrailingZeros().toPlainString();
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String readAmount() {
        try {
            return normalizeAmount(preferences.getString(amountKey, "0"));
        } catch (ClassCastException ignored) {
            return null;
        }
    }

    /** UI-thread, display-only updates; deliberately does not post starBalanceUpdated. */
    public void addListener(Runnable listener) {
        if (listener == null || listeners.contains(listener)) {
            return;
        }
        if (listeners.isEmpty()) {
            preferences.registerOnSharedPreferenceChangeListener(preferenceListener);
        }
        listeners.add(listener);
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
        if (listeners.isEmpty()) {
            preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        }
    }

    private void notifyDisplayChanged() {
        for (Runnable listener : new ArrayList<>(listeners)) {
            listener.run();
        }
    }
}
