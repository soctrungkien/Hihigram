package app.exteraless.math;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.config.ConfigItem;

public final class InlineMathConfig {

    private InlineMathConfig() {
    }

    public static final ConfigItem inlineMathResult = NekoConfig.addConfig("InlineMathResult", ConfigItem.configTypeBool, true);
    public static final ConfigItem inlineMathCalculator = NekoConfig.addConfig("InlineMathCalculator", ConfigItem.configTypeBool, true);
    public static final ConfigItem inlineMathCurrency = NekoConfig.addConfig("InlineMathCurrency", ConfigItem.configTypeBool, true);
    public static final ConfigItem inlineMathUnits = NekoConfig.addConfig("InlineMathUnits", ConfigItem.configTypeBool, true);
    public static final ConfigItem inlineMathTimeZones = NekoConfig.addConfig("InlineMathTimeZones", ConfigItem.configTypeBool, true);
    public static final ConfigItem inlineMathGrouping = NekoConfig.addConfig("InlineMathGrouping", ConfigItem.configTypeBool, true);
    public static final ConfigItem inlineMathDegrees = NekoConfig.addConfig("InlineMathDegrees", ConfigItem.configTypeBool, true);
    public static final ConfigItem inlineMathCalcmula = NekoConfig.addConfig("InlineMathCalcmula", ConfigItem.configTypeBool, true);
    public static final ConfigItem inlineMathMeasureSystem = NekoConfig.addConfig("InlineMathMeasureSystem", ConfigItem.configTypeInt, InlineResults.MEASURE_AUTO);
    public static final ConfigItem inlineMathTargetCurrency = NekoConfig.addConfig("InlineMathTargetCurrency", ConfigItem.configTypeString, "");

    public static void ensureLoaded() {
        // Trigger static initialization via NekoConfig
    }
}
