package xyz.nextalone.nagram;

public class NaConfig {
    public static final NaConfig INSTANCE = new NaConfig();
    private final Config config = new Config();

    public Config getAutoRead() {
        return config;
    }

    public static class Config {
        public boolean enabled;
        public int readCalls, writeCalls;

        public boolean Bool() {
            readCalls++;
            return enabled;
        }

        public void setConfigBool(boolean value) {
            writeCalls++;
            enabled = value;
        }
    }
}
