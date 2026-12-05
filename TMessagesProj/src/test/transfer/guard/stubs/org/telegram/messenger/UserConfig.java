package org.telegram.messenger;

public class UserConfig {
    public static final int MAX_ACCOUNT_COUNT = 2;
    public static UserConfig[] instances = { new UserConfig(101), new UserConfig(202) };
    public boolean activated = true;
    public long userId;
    public UserConfig(long id) { userId = id; }
    public static UserConfig getInstance(int account) { return instances[account]; }
    public boolean isClientActivated() { return activated; }
    public long getClientUserId() { return activated ? userId : 0; }
}
