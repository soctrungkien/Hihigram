package app.exteraless.privacy;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.config.ConfigItem;

public final class BotPrivacyConfig {

    private BotPrivacyConfig() {
    }

    public static final ConfigItem botPrivacyEnabled = NekoConfig.addConfig("BotPrivacyEnabled", ConfigItem.configTypeBool, false);
    public static final ConfigItem botPrivacyUserId = NekoConfig.addConfig("BotPrivacyUserId", ConfigItem.configTypeLong, 0L);
    public static final ConfigItem botPrivacyAlwaysAsk = NekoConfig.addConfig("BotPrivacyAlwaysAsk", ConfigItem.configTypeBool, false);

    public static void init() {
        // Trigger static initialization via NekoConfig
    }
}
