package org.telegram.messenger;

// These baseline tests keep the logged-in identity stable. See transfer/guard for broader coverage.
public class UserConfig {
    public static final int MAX_ACCOUNT_COUNT = 2;
    public static UserConfig getInstance(int account) { return new UserConfig(); }
    public boolean isClientActivated() { return true; }
    public long getClientUserId() { return 100; }
}
