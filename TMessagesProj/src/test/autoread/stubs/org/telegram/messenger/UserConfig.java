package org.telegram.messenger;

public class UserConfig {
    public static final int MAX_ACCOUNT_COUNT = 4;
    public static int selectedAccount;
    private static final UserConfig[] INSTANCES = {
            new UserConfig(), new UserConfig(), new UserConfig(), new UserConfig()
    };

    public long owner;
    public boolean active;

    public static UserConfig getInstance(int account) {
        return INSTANCES[account];
    }

    public boolean isClientActivated() {
        return active;
    }

    public long getClientUserId() {
        return owner;
    }
}
