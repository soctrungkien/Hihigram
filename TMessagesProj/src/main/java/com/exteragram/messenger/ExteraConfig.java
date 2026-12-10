package com.exteragram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import com.exteragram.messenger.backup.PreferencesUtils.BackupItem;
import com.exteragram.messenger.badges.BadgesController;
import com.exteragram.messenger.export.ExportSettings;
import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.translator.TranslatorUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.AvatarCornerHelper;
import org.telegram.messenger.SharedConfig;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class ExteraConfig {
    public static final String CONFIG_NAME = "exteraconfig";
    public static final int SECTION_RADIUS_MAX_DP = 28;
    private static final int DEFAULT_SECTION_RADIUS_DP = 20;
    private static final Set<String> DEFAULT_LYRICS_PROVIDERS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("lrclib", "lrcmux")));

    private static final Object sync = new Object();
    private static boolean configLoaded;
    private static boolean initialized;

    public static SharedPreferences preferences;
    public static SharedPreferences.Editor editor;
    public static boolean pluginsEngine;
    public static boolean pluginsSafeMode;
    public static boolean pluginsDevMode;
    public static boolean pluginsCompactView;
    public static boolean pluginsDisableArtOpts;
    public static boolean pluginsPySdkAutoUpdate;
    public static boolean pluginsPySdkBetaVersions;
    public static boolean pluginsStaticAnalysis = true;
    public static long sdkUpdateScheduleTimestamp;
    public static Set<String> pinnedPlugins = Collections.emptySet();
    public static boolean showFeedTab;
    public static boolean useOfficialNews;
    public static boolean showFeedUnreadCounter = true;
    public static boolean forceSnow;
    public static int eventType;

    public static int iconPack = 1;
    public static String editingIconPackId;

    public static int exportTypes = ExportSettings.DefaultTypes;
    public static int exportFullChats = ExportSettings.DefaultFullChats;
    public static int exportMediaTypes = ExportSettings.MediaSettings.Photo;
    public static long exportSizeLimit = 8L * 1024 * 1024;
    public static ExportSettings.Format exportFormat = ExportSettings.Format.Html;
    public static String exportFolder = "";

    private static final BackupItem[] BACKUP_KEYS = new BackupItem[]{
            new BackupItem("filterZalgo"),
            new BackupItem("cameraType", Integer.class),
            new BackupItem("extendedFramesPerSecond"),
            new BackupItem("cameraStabilization"),
            new BackupItem("cameraMirrorMode"),
            new BackupItem("videoMessagesCamera", Integer.class),
            new BackupItem("rememberLastUsedCamera"),
            new BackupItem("startWithWideAngleCamera"),
            new BackupItem("zoomSlider"),
            new BackupItem("staticZoom"),
            new BackupItem("lyricsProviders", Set.class),
            new BackupItem("sectionRadius", Float.class),
            new BackupItem("sectionsSeparatedHeaders"),
            new BackupItem("flashWarmth", Float.class),
            new BackupItem("flashIntensity", Float.class),
            new BackupItem("pluginsStaticAnalysis"),
            new BackupItem("pluginsDevMode"),
            new BackupItem("pluginsSafeMode"),
            new BackupItem("pluginsCompactView"),
            new BackupItem("pluginsDisableArtOpts"),
            new BackupItem("pluginsPySdkAutoUpdate"),
            new BackupItem("pluginsPySdkBetaVersions"),
            new BackupItem("pinnedPlugins", Set.class),
            new BackupItem("sdkUpdateScheduleTimestamp", Long.class),
            new BackupItem("showFeedTab"),
            new BackupItem("showFeedUnreadCounter"),
            new BackupItem("forceSnow"),
            new BackupItem("eventType", Integer.class),
            new BackupItem("customSavePath", String.class),
            new BackupItem("newLoadingStyle"),
            new BackupItem("newChatHeaderStyle"),
            new BackupItem("messageExportWatermark"),
            new BackupItem("messageExportAuthors"),
            new BackupItem("messageExportTime"),
            new BackupItem("messageExportSource"),
            new BackupItem("targetLang", String.class),
            new BackupItem("iconPack", Integer.class),
            new BackupItem("editingIconPackId", String.class),
            new BackupItem("exportTypes", Integer.class),
            new BackupItem("exportFullChats", Integer.class),
            new BackupItem("exportMediaTypes", Integer.class),
            new BackupItem("exportSizeLimit", Long.class),
            new BackupItem("exportFormat", Integer.class),
            new BackupItem("exportFolder", String.class)
    };

    private ExteraConfig() {
    }

    public enum DrawerItem {
        PLUGINS(102);

        public final int id;

        DrawerItem(int id) {
            this.id = id;
        }

        public static DrawerItem getById(int id) {
            for (DrawerItem item : values()) {
                if (item.id == id) {
                    return item;
                }
            }
            return null;
        }
    }

    public static void loadConfig() {
        synchronized (sync) {
            if (configLoaded) {
                return;
            }
            Context context = ApplicationLoader.applicationContext;
            if (context == null) {
                return;
            }
            preferences = context.getSharedPreferences(CONFIG_NAME, Context.MODE_PRIVATE);
            editor = preferences.edit();
            pluginsEngine = PluginsController.isPluginEngineSupported() && preferences.getBoolean("pluginsEngine", false);
            pluginsSafeMode = preferences.getBoolean("pluginsSafeMode", false);
            pluginsDevMode = preferences.getBoolean("pluginsDevMode", false);
            pluginsCompactView = preferences.getBoolean("pluginsCompactView", false);
            pluginsDisableArtOpts = preferences.getBoolean("pluginsDisableArtOpts", false);
            pluginsPySdkAutoUpdate = preferences.getBoolean("pluginsPySdkAutoUpdate", false);
            pluginsPySdkBetaVersions = preferences.getBoolean("pluginsPySdkBetaVersions", false);
            pluginsStaticAnalysis = preferences.getBoolean("pluginsStaticAnalysis", true);
            sdkUpdateScheduleTimestamp = preferences.getLong("sdkUpdateScheduleTimestamp", 0L);
            pinnedPlugins = new HashSet<>(preferences.getStringSet("pinnedPlugins", Collections.emptySet()));
            showFeedTab = preferences.getBoolean("showFeedTab", false);
            useOfficialNews = preferences.getBoolean("useOfficialNews", false);
            showFeedUnreadCounter = preferences.getBoolean("showFeedUnreadCounter", true);
            forceSnow = preferences.getBoolean("forceSnow", false);
            eventType = preferences.getInt("eventType", 0);
            iconPack = preferences.getInt("iconPack", 1);
            editingIconPackId = preferences.getString("editingIconPackId", null);
            exportTypes = preferences.getInt("exportTypes", ExportSettings.DefaultTypes);
            exportFullChats = preferences.getInt("exportFullChats", ExportSettings.DefaultFullChats);
            exportMediaTypes = preferences.getInt("exportMediaTypes", ExportSettings.MediaSettings.Photo);
            exportSizeLimit = preferences.getLong("exportSizeLimit", 8L * 1024 * 1024);
            ExportSettings.Format[] formats = ExportSettings.Format.values();
            int formatIndex = preferences.getInt("exportFormat", ExportSettings.Format.Html.ordinal());
            exportFormat = formats[formatIndex >= 0 && formatIndex < formats.length ? formatIndex : 0];
            exportFolder = preferences.getString("exportFolder", "");
            configLoaded = true;
        }
    }

    public static void reloadConfig() {
        synchronized (sync) {
            configLoaded = false;
        }
        loadConfig();
    }

    public static SharedPreferences getPreferences() {
        if (preferences == null) {
            loadConfig();
        }
        return preferences;
    }

    public static SharedPreferences.Editor getEditor() {
        if (editor == null) {
            loadConfig();
        }
        return editor;
    }

    public static BackupItem[] getBackupKeys() {
        return BACKUP_KEYS.clone();
    }

    private static boolean getBoolean(String key, boolean defaultValue) {
        SharedPreferences p = getPreferences();
        return p == null ? defaultValue : p.getBoolean(key, defaultValue);
    }

    private static void setBoolean(String key, boolean value) {
        SharedPreferences.Editor e = getEditor();
        if (e != null) {
            e.putBoolean(key, value).apply();
        }
    }

    private static int getInt(String key, int defaultValue) {
        SharedPreferences p = getPreferences();
        return p == null ? defaultValue : p.getInt(key, defaultValue);
    }

    private static void setInt(String key, int value) {
        SharedPreferences.Editor e = getEditor();
        if (e != null) {
            e.putInt(key, value).apply();
        }
    }

    private static long getLong(String key, long defaultValue) {
        SharedPreferences p = getPreferences();
        return p == null ? defaultValue : p.getLong(key, defaultValue);
    }

    private static void setLong(String key, long value) {
        SharedPreferences.Editor e = getEditor();
        if (e != null) {
            e.putLong(key, value).apply();
        }
    }

    private static float getFloat(String key, float defaultValue) {
        SharedPreferences p = getPreferences();
        return p == null ? defaultValue : p.getFloat(key, defaultValue);
    }

    private static void setFloat(String key, float value) {
        SharedPreferences.Editor e = getEditor();
        if (e != null) {
            e.putFloat(key, value).apply();
        }
    }

    private static String getString(String key, String defaultValue) {
        SharedPreferences p = getPreferences();
        return p == null ? defaultValue : p.getString(key, defaultValue);
    }

    private static void setString(String key, String value) {
        SharedPreferences.Editor e = getEditor();
        if (e != null) {
            e.putString(key, value).apply();
        }
    }

    public static boolean getShowFeedTab() {
        loadConfig();
        return showFeedTab;
    }

    public static void setShowFeedTab(boolean value) {
        loadConfig();
        showFeedTab = value;
        editor.putBoolean("showFeedTab", value).apply();
    }

    public static boolean getUseOfficialNews() {
        loadConfig();
        return useOfficialNews;
    }

    public static void setUseOfficialNews(boolean value) {
        loadConfig();
        useOfficialNews = value;
        editor.putBoolean("useOfficialNews", value).apply();
    }

    public static boolean getShowFeedUnreadCounter() {
        loadConfig();
        return showFeedUnreadCounter;
    }

    public static void setShowFeedUnreadCounter(boolean value) {
        loadConfig();
        showFeedUnreadCounter = value;
        editor.putBoolean("showFeedUnreadCounter", value).apply();
    }

    public static boolean getForceSnow() {
        loadConfig();
        return forceSnow;
    }

    public static void setForceSnow(boolean value) {
        loadConfig();
        forceSnow = value;
        editor.putBoolean("forceSnow", value).apply();
    }

    public static int getEventType() {
        loadConfig();
        return eventType;
    }

    public static void setEventType(int value) {
        loadConfig();
        eventType = value;
        editor.putInt("eventType", value).apply();
    }

    private static int defaultCameraTypeIndex() {
        try {
            return SharedConfig.getDevicePerformanceClass() == SharedConfig.PERFORMANCE_CLASS_HIGH
                    ? CameraType.CAMERA_X.ordinal()
                    : CameraType.CAMERA_1.ordinal();
        } catch (Throwable ignore) {
            return CameraType.CAMERA_1.ordinal();
        }
    }

    public static CameraType getCameraType() {
        CameraType[] values = CameraType.values();
        int index = getInt("cameraType", defaultCameraTypeIndex());
        return values[index >= 0 && index < values.length ? index : 0];
    }

    public static VideoMessagesCamera getVideoMessagesCamera() {
        VideoMessagesCamera[] values = VideoMessagesCamera.values();
        int index = getInt("videoMessagesCamera", VideoMessagesCamera.FRONT.ordinal());
        return values[index >= 0 && index < values.length ? index : 0];
    }

    public static void setVideoMessagesCamera(VideoMessagesCamera value) {
        setInt("videoMessagesCamera", value.ordinal());
    }

    public static boolean getExtendedFramesPerSecond() {
        return getBoolean("extendedFramesPerSecond", false);
    }

    public static boolean getCameraStabilization() {
        return getBoolean("cameraStabilization", false);
    }

    public static boolean getCameraMirrorMode() {
        return getBoolean("cameraMirrorMode", true);
    }

    public static boolean getRememberLastUsedCamera() {
        return getBoolean("rememberLastUsedCamera", false);
    }

    public static boolean getStartWithWideAngleCamera() {
        return getBoolean("startWithWideAngleCamera", false);
    }

    public static boolean getZoomSlider() {
        return getBoolean("zoomSlider", true);
    }

    public static boolean getStaticZoom() {
        return getBoolean("staticZoom", false);
    }

    public static float getFlashWarmth() {
        return getFloat("flashWarmth", .5f);
    }

    public static void setFlashWarmth(float value) {
        setFloat("flashWarmth", value);
    }

    public static float getFlashIntensity() {
        return getFloat("flashIntensity", 1f);
    }

    public static void setFlashIntensity(float value) {
        setFloat("flashIntensity", value);
    }

    public static boolean getFilterZalgo() {
        return getBoolean("filterZalgo", true);
    }

    public static Set<String> getLyricsProviders() {
        SharedPreferences p = getPreferences();
        return p == null ? DEFAULT_LYRICS_PROVIDERS : p.getStringSet("lyricsProviders", DEFAULT_LYRICS_PROVIDERS);
    }

    public static int getSectionRadiusDp() {
        float radius = getFloat("sectionRadius", DEFAULT_SECTION_RADIUS_DP);
        if (!Float.isFinite(radius)) {
            radius = DEFAULT_SECTION_RADIUS_DP;
        }
        return Math.round(Math.max(0f, Math.min(radius, SECTION_RADIUS_MAX_DP)));
    }

    public static boolean getSectionsSeparatedHeaders() {
        return getBoolean("sectionsSeparatedHeaders", true);
    }

    public static int getAvatarCorners(float size, boolean px, boolean forum) {
        return px ? AvatarCornerHelper.getAvatarRoundRadiusPx(size, forum) : AvatarCornerHelper.getAvatarRoundRadius(size, forum);
    }

    public static String getCustomSavePath() {
        return getString("customSavePath", "exteraGram");
    }

    public static boolean getNewLoadingStyle() {
        return getBoolean("newLoadingStyle", true);
    }

    public static boolean getNewChatHeaderStyle() {
        return getBoolean("newChatHeaderStyle", false);
    }

    public static boolean getMessageExportWatermark() {
        return getBoolean("messageExportWatermark", true);
    }

    public static void setMessageExportWatermark(boolean value) {
        setBoolean("messageExportWatermark", value);
    }

    public static boolean getMessageExportAuthors() {
        return getBoolean("messageExportAuthors", false);
    }

    public static void setMessageExportAuthors(boolean value) {
        setBoolean("messageExportAuthors", value);
    }

    public static boolean getMessageExportTime() {
        return getBoolean("messageExportTime", true);
    }

    public static void setMessageExportTime(boolean value) {
        setBoolean("messageExportTime", value);
    }

    public static boolean getMessageExportSource() {
        return getBoolean("messageExportSource", true);
    }

    public static void setMessageExportSource(boolean value) {
        setBoolean("messageExportSource", value);
    }

    public static String getTargetLang() {
        return getString("targetLang", TranslatorUtils.TARGET_LANG_FOLLOW_APP);
    }

    public static void setTargetLang(String value) {
        setString("targetLang", value);
    }

    public static int getIconPack() {
        loadConfig();
        return iconPack;
    }

    public static void setIconPack(int value) {
        loadConfig();
        iconPack = value;
        setInt("iconPack", value);
    }

    public static String getEditingIconPackId() {
        loadConfig();
        return editingIconPackId;
    }

    public static void setEditingIconPackId(String value) {
        loadConfig();
        editingIconPackId = value;
        setString("editingIconPackId", value);
    }

    public static int getExportTypes() {
        loadConfig();
        return exportTypes;
    }

    public static void setExportTypes(int value) {
        loadConfig();
        exportTypes = value;
        setInt("exportTypes", value);
    }

    public static int getExportFullChats() {
        loadConfig();
        return exportFullChats;
    }

    public static void setExportFullChats(int value) {
        loadConfig();
        exportFullChats = value;
        setInt("exportFullChats", value);
    }

    public static int getExportMediaTypes() {
        loadConfig();
        return exportMediaTypes;
    }

    public static void setExportMediaTypes(int value) {
        loadConfig();
        exportMediaTypes = value;
        setInt("exportMediaTypes", value);
    }

    public static long getExportSizeLimit() {
        loadConfig();
        return exportSizeLimit;
    }

    public static void setExportSizeLimit(long value) {
        loadConfig();
        exportSizeLimit = value;
        setLong("exportSizeLimit", value);
    }

    public static ExportSettings.Format getExportFormat() {
        loadConfig();
        return exportFormat;
    }

    public static void setExportFormat(ExportSettings.Format value) {
        loadConfig();
        exportFormat = value;
        setInt("exportFormat", value.ordinal());
    }

    public static String getExportFolder() {
        loadConfig();
        return exportFolder;
    }

    public static void setExportFolder(String value) {
        loadConfig();
        exportFolder = value;
        setString("exportFolder", value);
    }

    public static void setPluginsSafeMode(boolean value) {
        loadConfig();
        pluginsSafeMode = value;
        setBoolean("pluginsSafeMode", value);
    }

    public static void init() {
        synchronized (sync) {
            if (initialized) {
                return;
            }
            initialized = true;
        }
        loadConfig();
        BadgesController.INSTANCE.init();
        PluginsController.getInstance().init(() -> PluginsController.getInstance().executeOnAppEvent(PluginsConstants.APP_START));
    }
}
