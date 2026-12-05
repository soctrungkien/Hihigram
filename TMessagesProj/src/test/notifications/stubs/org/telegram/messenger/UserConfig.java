package org.telegram.messenger;
public class UserConfig {
    public static final int MAX_ACCOUNT_COUNT=4;
    private static final UserConfig[] instances={new UserConfig(),new UserConfig(),new UserConfig(),new UserConfig()};
    public long owner; public boolean active;
    public static UserConfig getInstance(int a) { return instances[a]; }
    public long getClientUserId() { return owner; }
    public boolean isClientActivated() { return active; }
}
