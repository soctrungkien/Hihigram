package com.exteragram.messenger.plugins;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.system.Os;
import android.text.TextUtils;
import android.view.View;

import androidx.core.content.FileProvider;

import com.chaquo.python.PyException;
import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import com.exteragram.messenger.ExteraConfig;
import com.exteragram.messenger.updater.PythonSdkUpdateDialog;
import com.exteragram.messenger.utils.AppUtils;
import com.exteragram.messenger.utils.network.RemoteUtils;
import com.exteragram.messenger.plugins.hooks.PluginsHooks;
import com.exteragram.messenger.plugins.models.CustomSetting;
import com.exteragram.messenger.plugins.models.DividerSetting;
import com.exteragram.messenger.plugins.models.EditTextSetting;
import com.exteragram.messenger.plugins.models.HeaderSetting;
import com.exteragram.messenger.plugins.models.InputSetting;
import com.exteragram.messenger.plugins.models.SelectorSetting;
import com.exteragram.messenger.plugins.models.SettingItem;
import com.exteragram.messenger.plugins.models.SwitchSetting;
import com.exteragram.messenger.plugins.models.TextSetting;
import com.exteragram.messenger.plugins.pip.PipController;
import com.exteragram.messenger.plugins.ui.PluginSettingsActivity;
import com.exteragram.messenger.plugins.ui.components.InstallPluginBottomSheet;
import com.exteragram.messenger.plugins.ui.components.PluginFileViewer;
import com.exteragram.messenger.plugins.utils.PluginArchiveHelper;
import com.exteragram.messenger.plugins.utils.PyObjectUtils;
import com.exteragram.messenger.plugins.utils.SdkSignature;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.DownloadController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.LaunchActivity;

import tw.nekomimi.nekogram.helpers.AppRestartHelper;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Collections;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class PythonPluginsEngine implements PluginsController.PluginsEngine {
    private static final java.util.regex.Pattern VERSION_REQUIREMENT_PATTERN =
            java.util.regex.Pattern.compile("^\\s*(>=|<=|==|!=|>|<)?\\s*v?(\\d+(?:\\.\\d+)*)\\s*$");

    // Plugin-class discovery. Kinds are ordered by how strongly the class satisfies the SDK
    // contract; duck-typed classes are accepted only when no SDK/Elyx class is available.
    private static final int PLUGIN_CLASS_KIND_DUCK = 0;
    private static final int PLUGIN_CLASS_KIND_ELYX = 1;
    private static final int PLUGIN_CLASS_KIND_BASE = 2;
    private static final String[] PLUGIN_LIFECYCLE_METHODS = {
            "on_plugin_load", "on_plugin_enable", "on_app_event", "on_plugin_unload",
            "get_settings", "create_settings"
    };
    private static final String[] INTERNAL_PYTHON_MODULES = {
            "elyxcore", "elyx", "base_plugin", "chaquopy", "java", "android",
            "legacy_plugin_adapter"
    };

    private static final String[] SDK_REQUIRED_MODULES = {"_sdk_version", "base_plugin", "plugin_settings"};
    private static final long MAX_SDK_VERSION_BYTES = 65536;
    // Keep staging and metadata reads within the same limit as PluginAnalyzer snapshots.
    private static final long MAX_PLUGIN_FILE_BYTES = 64L * 1024 * 1024;
    private static final String SDK_SHIMS_DIR = "python_shims";
    public static final String INSTALL_CANCELLED = "__plugin_install_cancelled__";

    public static final PythonPluginsEngine INSTANCE = new PythonPluginsEngine();
    private static File SDK_DIR;
    private static File SDK_COMPAT_SHIMS_DIR;
    public static String SDK_VERSION;
    public static boolean SDK_BETA = false;

    public volatile PyObject basePluginClass;
    private volatile PyObject accountHookDispatcher;
    public PyObject debuggerListener;
    private PyObject devServerClass;
    public static volatile boolean sdkInitialized;
    private volatile Python python;
    // SDK modules remain imported when only the plugin engine shuts down.
    private boolean sdkImportedInProcess;

    public final ConcurrentHashMap<String, PyObject> pluginInstances = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ConcurrentHashMap<String, Object>> settingsCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<String>> pluginDependencyPaths = new ConcurrentHashMap<>();
    // Paths attached to the interpreter, including paths whose last owner was released.
    private final Set<String> insertedDependencyPaths = new java.util.LinkedHashSet<>();

    @FunctionalInterface
    public interface PyMethodCaller<T> {
        PyObject call(PyObject plugin, T value);
    }

    public ConcurrentHashMap<String, PyObject> getPluginInstances() {
        return pluginInstances;
    }

    public PyObject getBasePluginClass() {
        return basePluginClass;
    }

    public void setBasePluginClass(PyObject basePluginClass) {
        this.basePluginClass = basePluginClass;
    }

    public PyObject getDebuggerListener() {
        return debuggerListener;
    }

    public static String getSDK_VERSION() {
        return SDK_VERSION;
    }

    public static void setSDK_VERSION(String version) {
        SDK_VERSION = version;
    }

    public static boolean getSDK_BETA() {
        return SDK_BETA;
    }

    public static void setSDK_BETA(boolean beta) {
        SDK_BETA = beta;
    }

    @Override
    public boolean canOpenInExternalApp() {
        return true;
    }

    private PluginsController getPluginsController() {
        return PluginsController.getInstance();
    }

    private synchronized Python getPython() {
        if (python == null) {
            initPython();
            if (python == null) {
                FileLog.e("Python initialization failed, unable to proceed.");
                return null;
            }
        }
        return initSdk() ? python : null;
    }

    private void initPython() {
        try {
            if (!Python.isStarted()) {
                Python.start(new AndroidPlatform(ApplicationLoader.applicationContext));
            }
            python = Python.getInstance();
            lastPythonError = null;
        } catch (Throwable e) {
            if (lastPythonError == null) {
                lastPythonError = describeThrowable(e);
            }
            FileLog.e("Failed to initialize Python", e);
        }
    }

    /** Message of the most recent Python.start() failure, or null if it succeeded. */
    static volatile String lastPythonError;

    private static String describeThrowable(Throwable e) {
        StringBuilder sb = new StringBuilder(e.getClass().getName());
        int depth = 0;
        for (Throwable c = e; c != null && depth < 8; c = c.getCause(), depth++) {
            if (c.getMessage() != null) {
                sb.append(depth == 0 ? ": " : " <- ").append(c.getMessage());
            }
        }
        return sb.toString();
    }

    @Override
    public boolean isPlugin(File file) {
        if (file == null) {
            return false;
        }
        if (file.isDirectory()) {
            boolean result = isPluginDirectory(file);
            if (!result) {
                FileLog.d("Python engine: directory has no entry module, not a plugin: " + file);
            }
            return result;
        }
        String lower = file.getName().toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(PluginsConstants.PLUGINS_EXT)
                || lower.endsWith(PluginsConstants.PLUGINS_EXT_ELYX)
                || lower.endsWith(PluginsConstants.PLUGINS_EXT_EAF);
    }

    @Override
    public boolean isPlugin(File file, MessageObject messageObject) {
        if (isPlugin(file)) {
            return true;
        }
        if (file == null || messageObject == null || messageObject.getDocumentName() == null) {
            return false;
        }
        // Downloads keep the document name in the DB even when the cached file lost its extension.
        String documentName = messageObject.getDocumentName().toLowerCase(java.util.Locale.ROOT);
        boolean result = documentName.endsWith(PluginsConstants.PLUGINS_EXT)
                || documentName.endsWith(PluginsConstants.PLUGINS_EXT_ELYX)
                || documentName.endsWith(PluginsConstants.PLUGINS_EXT_EAF);
        if (result) {
            FileLog.d("Python engine: " + documentName + " is a plugin although local file is " + file.getName());
        }
        return result;
    }

    /** A plugin directory keeps the whole plugin: main module, assets, strings, libs. */
    public static boolean isPluginDirectory(File dir) {
        if (dir == null || !dir.isDirectory()) {
            return false;
        }
        File main = PluginArchiveHelper.findMain(dir);
        if (main == null) {
            return false;
        }
        if (PluginArchiveHelper.containsDex(dir)) {
            // Both payloads present: only an explicit Python entry point at the root
            // wins, otherwise the compiled plugin is the real entry point.
            File parent = main.getParentFile();
            String name = main.getName();
            return parent != null && parent.equals(dir)
                    && (name.equals("main.py") || name.equals("plugin.py") || name.equals("__init__.py"));
        }
        return true;
    }

    /**
     * True when the tree carries Elyx metadata or a refmap even without a Python entry
     * module. Structured archives can be metadata-only and are still install candidates.
     */
    public static boolean hasStructuredMetadata(File dir) {
        return PluginArchiveHelper.findMetadataFile(dir) != null;
    }

    /** Directory that stores an installed plugin's files (new format). */
    public File getPluginDir(String pluginId) {
        return TextUtils.isEmpty(pluginId) ? null : new File(getPluginsController().pluginsDir, pluginId);
    }

    /** Main Python module of an installed plugin, file- or directory-based. */
    public File getPluginMainFile(String pluginId) {
        if (TextUtils.isEmpty(pluginId)) {
            return null;
        }
        File dir = getPluginDir(pluginId);
        if (dir != null && dir.isDirectory()) {
            return PluginArchiveHelper.findMain(dir);
        }
        File file = new File(getPluginsController().pluginsDir, pluginId + ".py");
        return file.isFile() ? file : null;
    }

    public boolean isDirectoryPlugin(String pluginId) {
        File dir = getPluginDir(pluginId);
        return dir != null && dir.isDirectory();
    }

    @Override
    public boolean isEngineAvailable() {
        return python != null && Python.isStarted() && sdkInitialized && basePluginClass != null;
    }

    @Override
    public void init(Runnable runnable) {
        PluginsController.runOnPluginsQueue(() -> initOnPluginsQueue(runnable));
    }

    private void initOnPluginsQueue(Runnable runnable) {
        long initStart = System.currentTimeMillis();
        try {
            if (!ExteraConfig.pluginsEngine || getPython() == null) {
                if (runnable != null) {
                    AndroidUtilities.runOnUIThread(runnable);
                }
                return;
            }
            long pythonMs = System.currentTimeMillis();
            if (!initSdk()) {
                if (runnable != null) {
                    AndroidUtilities.runOnUIThread(runnable);
                }
                return;
            }
            FileLog.d("init: getPython+initSdk took " + (System.currentTimeMillis() - pythonMs) + "ms");
            app.exteraless.plugins.PythonThreadState.pinCurrentThread();
            if (!ExteraConfig.pluginsSafeMode) {
                AndroidUtilities.runOnUIThread(Updater::checkUpdates, 5000L);
            }
            try {
                String[] migratedKeys = (String[]) getPython()
                        .getModule("plugin_settings")
                        .callAttr("init", getPluginsController().pluginsDir.getAbsolutePath(), getPluginsController().preferences.getAll())
                        .toJava(String[].class);
                if (migratedKeys != null && migratedKeys.length > 0) {
                    SharedPreferences.Editor editor = getPluginsController().preferences.edit();
                    for (String key : migratedKeys) {
                        editor.remove(key);
                    }
                    editor.apply();
                    FileLog.d("Migrated " + migratedKeys.length + " plugin settings from SharedPreferences to JSON.");
                }
            } catch (PyException e) {
                FileLog.e("Failed to initialize plugin_settings module", e);
            }
            migrateLegacyPluginSettings();
            checkDevServer();
            FileLog.d("init: total took " + (System.currentTimeMillis() - initStart) + "ms");
            loadPlugins(runnable);
        } catch (Throwable t) {
            FileLog.e("Failed to initialize Python plugin engine", t);
            if (runnable != null) {
                AndroidUtilities.runOnUIThread(runnable);
            }
        }
    }

    private synchronized boolean initSdk() {
        if (python == null || sdkInitialized) {
            return sdkInitialized;
        }
        if (SDK_DIR == null) {
            SDK_DIR = new File(new File(ApplicationLoader.getFilesDirFixed(), "chaquopy"), "plugins-sdk");
            if (!SDK_DIR.exists() && !SDK_DIR.mkdirs()) {
                FileLog.e("Failed to create plugin SDK dir: " + SDK_DIR);
                return false;
            }
        }
        if (SDK_COMPAT_SHIMS_DIR == null) {
            SDK_COMPAT_SHIMS_DIR = new File(ApplicationLoader.getFilesDirFixed(), SDK_SHIMS_DIR);
        }
        File requestSdkFromApkFile = Updater.requestSdkFromApkFile();
        File sdkUpdateFile = Updater.getPythonSdkUpdateFile();
        File currentSdkFile = Updater.getPythonCurrentSdkFile();
        boolean fromApk = requestSdkFromApkFile.exists();
        if (sdkImportedInProcess && (fromApk || sdkUpdateFile.exists())) {
            FileLog.w("SDK replacement requires an application restart; keeping pending SDK files intact.");
            Updater.restartApp();
            return false;
        }
        if (!fromApk && sdkUpdateFile.exists()) {
            try {
                copyFile(sdkUpdateFile, currentSdkFile);
                installSdkArchive(currentSdkFile, false);
            } catch (IOException e) {
                FileLog.e("Failed to install updated Python SDK archive", e);
                fromApk = true;
            }
        }
        File vFile = new File(SDK_DIR, "v.txt");
        if (vFile.exists()) {
            try (InputStream inputStream = new FileInputStream(vFile)) {
                String content = readStreamFully(inputStream, MAX_SDK_VERSION_BYTES).trim();
                boolean installedBeta = content.endsWith("|1");
                int separator = content.indexOf('|');
                String installedVersion = separator >= 0 ? content.substring(0, separator) : content;
                try (InputStream assetStream = ApplicationLoader.applicationContext.getAssets().open("plugins_pysdk/v.txt");
                     BufferedReader reader = new BufferedReader(new InputStreamReader(assetStream, StandardCharsets.UTF_8))) {
                    StringBuilder builder = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        builder.append(line).append('\n');
                    }
                    String apkVersion = builder.toString().trim();
                    if (AppUtils.compareVersions(installedBeta ? ">=" : ">", apkVersion, installedVersion)) {
                        fromApk = true;
                    }
                }
            } catch (IOException e) {
                FileLog.e("Failed to read Python SDK version (v.txt) from APK assets", e);
                return false;
            }
        }
        if (fromApk || !isSdkDirValid(SDK_DIR)) {
            if (sdkImportedInProcess) {
                FileLog.w("SDK restoration requires an application restart.");
                Updater.restartApp();
                return false;
            }
            if (!fromApk) {
                FileLog.w("Python SDK directory is missing required files. Restoring SDK from APK.");
            }
            deleteRecursive(SDK_DIR);
            try {
                InputStream sdkStream = Updater.sdkFromApk();
                try {
                    copyStream(sdkStream, currentSdkFile);
                } finally {
                    sdkStream.close();
                }
                installSdkArchive(currentSdkFile, true);
                deleteFileIfExists(requestSdkFromApkFile);
            } catch (IOException e) {
                FileLog.e("Failed to install Python SDK from APK", e);
                return false;
            }
        }
        Updater.deleteSdkUpdateFile();
        if (!preparePythonCompatShims()) {
            FileLog.e("Failed to prepare plugin SDK Python shims");
        }
        try {
            PyObject sys = python.getModule("sys");
            PyObject sysPath = sys.get("path");
            if (sysPath != null) {
                sysPath.callAttr("append", SDK_DIR.getAbsolutePath());
                if (SDK_COMPAT_SHIMS_DIR != null && SDK_COMPAT_SHIMS_DIR.exists()) {
                    sysPath.callAttr("append", SDK_COMPAT_SHIMS_DIR.getAbsolutePath());
                }
            }
            sdkImportedInProcess = true;
            PyObject sdkVersionModule = python.getModule("_sdk_version");
            PyObject startResult = sdkVersionModule.callAttr("__start__");
            boolean started = startResult != null && startResult.toBoolean();
            accountHookDispatcher = started ? sdkVersionModule.get("_call_account_hook") : null;
            sdkInitialized = started;
            // The SDK is now pure Python (bundled in assets/plugins_pysdk), so the
            // Cython .so version / safe-mode checks that used to need patching are gone.
            if (sdkInitialized) {
                // "elyx" is the public alias of the "elyxcore" package (the zip only ships
                // elyxcore/); force the import first so the alias registers.
                try {
                    PyObject elyxCoreModule = python.getModule("elyxcore");
                    if (elyxCoreModule != null) {
                        PyObject sysAlias = python.getModule("sys");
                        PyObject modulesDict = sysAlias.get("modules");
                        if (modulesDict != null) {
                            modulesDict.callAttr("setdefault", "elyx", elyxCoreModule);
                        }
                    }
                } catch (Throwable t) {
                    FileLog.e("Failed to register elyx alias", t);
                }
            }
            PyObject versionAttr = sdkVersionModule.get("__version__");
            if (versionAttr != null) {
                String version = versionAttr.toJava(String.class);
                if (version != null) {
                    SDK_VERSION = version;
                }
            }
            PyObject betaAttr = sdkVersionModule.get("__beta__");
            if (betaAttr != null) {
                Boolean beta = betaAttr.toJava(Boolean.TYPE);
                if (beta != null) {
                    SDK_BETA = beta;
                }
            }
            if (basePluginClass == null && sdkInitialized && !ExteraConfig.pluginsSafeMode) {
                try {
                    requireBasePluginClass();
                } catch (Exception e) {
                    FileLog.e("Failed to load BasePlugin class", e);
                }
            }
            return sdkInitialized;
        } catch (Throwable t) {
            FileLog.e("Failed to initialize Python SDK bootstrap", t);
            try {
                Updater.restoreSdkFromApk();
            } catch (Throwable t2) {
                FileLog.e("Failed to schedule Python SDK restore from APK", t2);
            }
            return false;
        }
    }

    private synchronized PyObject requireBasePluginClass() throws Exception {
        if (ExteraConfig.pluginsSafeMode) {
            throw new Exception("Plugins cannot be enabled while safe mode is active");
        }
        if (!sdkInitialized) {
            throw new Exception("Python plugin SDK is not initialized");
        }
        if (basePluginClass != null) {
            return basePluginClass;
        }
        if (python == null) {
            throw new Exception("Python interpreter is not initialized");
        }
        try {
            PyObject klass = python.getModule("base_plugin").get("BasePlugin");
            if (klass == null) {
                throw new Exception("BasePlugin class is missing from the Python SDK");
            }
            basePluginClass = klass;
            return klass;
        } catch (Throwable t) {
            throw new Exception("Failed to initialize Python plugin runtime", t);
        }
    }

    private static boolean sdkModuleExists(File sdkDir, String moduleName) {
        if (new File(sdkDir, moduleName + ".so").exists()) {
            return true;
        }
        return new File(sdkDir, moduleName + ".pyc").exists();
    }

    private static void deleteFileIfExists(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        try {
            if (!file.delete()) {
                FileLog.e("Failed to delete file: " + file);
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
    }

    private static boolean isSdkDirValid(File sdkDir) {
        if (sdkDir == null || !sdkDir.isDirectory()) {
            return false;
        }
        for (String module : SDK_REQUIRED_MODULES) {
            if (!sdkModuleExists(sdkDir, module)) {
                return false;
            }
        }
        return true;
    }

    private boolean preparePythonCompatShims() {
        if (SDK_COMPAT_SHIMS_DIR == null) {
            return false;
        }
        File marker = new File(SDK_COMPAT_SHIMS_DIR, "com/exteragram/messenger/plugins/utils/__init__.py");
        if (marker.exists()) {
            return true;
        }
        deleteRecursive(SDK_COMPAT_SHIMS_DIR);
        if (!SDK_COMPAT_SHIMS_DIR.exists() && !SDK_COMPAT_SHIMS_DIR.mkdirs()) {
            return false;
        }
        Map<String, String> shims = new LinkedHashMap<>();
        shims.put("com/__init__.py", "");
        shims.put("com/android/__init__.py", "");
        shims.put("com/android/dx/__init__.py",
                "from java import jclass\n" +
                "Code = jclass('com.android.dx.Code')\n" +
                "Comparison = jclass('com.android.dx.Comparison')\n" +
                "DexMaker = jclass('com.android.dx.DexMaker')\n" +
                "FieldId = jclass('com.android.dx.FieldId')\n" +
                "Label = jclass('com.android.dx.Label')\n" +
                "Local = jclass('com.android.dx.Local')\n" +
                "MethodId = jclass('com.android.dx.MethodId')\n" +
                "TypeId = jclass('com.android.dx.TypeId')\n");
        shims.put("com/exteragram/__init__.py", "");
        shims.put("com/exteragram/messenger/__init__.py",
                "from java import jclass\n" +
                "ExteraConfig = jclass('com.exteragram.messenger.ExteraConfig')\n");
        shims.put("com/exteragram/messenger/utils/__init__.py",
                "from java import jclass\n" +
                "AppUtils = jclass('com.exteragram.messenger.utils.AppUtils')\n");
        shims.put("com/exteragram/messenger/plugins/__init__.py",
                "from java import jclass\n" +
                "Plugin = jclass('com.exteragram.messenger.plugins.Plugin')\n" +
                "PluginsController = jclass('com.exteragram.messenger.plugins.PluginsController')\n" +
                "PluginsConstants = jclass('com.exteragram.messenger.plugins.PluginsConstants')\n");
        shims.put("com/exteragram/messenger/plugins/hooks/__init__.py",
                "from java import jclass\n" +
                "HookFilter = jclass('com.exteragram.messenger.plugins.hooks.HookFilter')\n");
        shims.put("com/exteragram/messenger/plugins/xposed/__init__.py",
                "from java import jclass\n" +
                "PyMethodHook = jclass('com.exteragram.messenger.plugins.xposed.PyMethodHook')\n" +
                "PyMethodReplacement = jclass('com.exteragram.messenger.plugins.xposed.PyMethodReplacement')\n");
        shims.put("com/exteragram/messenger/plugins/models/__init__.py",
                "from java import jclass\n" +
                "CustomSetting = jclass('com.exteragram.messenger.plugins.models.CustomSetting')\n" +
                "SettingItem = jclass('com.exteragram.messenger.plugins.models.SettingItem')\n" +
                "SwitchSetting = jclass('com.exteragram.messenger.plugins.models.SwitchSetting')\n" +
                "SelectorSetting = jclass('com.exteragram.messenger.plugins.models.SelectorSetting')\n" +
                "InputSetting = jclass('com.exteragram.messenger.plugins.models.InputSetting')\n" +
                "TextSetting = jclass('com.exteragram.messenger.plugins.models.TextSetting')\n" +
                "HeaderSetting = jclass('com.exteragram.messenger.plugins.models.HeaderSetting')\n" +
                "DividerSetting = jclass('com.exteragram.messenger.plugins.models.DividerSetting')\n" +
                "EditTextSetting = jclass('com.exteragram.messenger.plugins.models.EditTextSetting')\n");
        shims.put("com/exteragram/messenger/plugins/ui/__init__.py",
                "from java import jclass\n" +
                "PluginSettingsActivity = jclass('com.exteragram.messenger.plugins.ui.PluginSettingsActivity')\n");
        shims.put("com/exteragram/messenger/plugins/ui/components/__init__.py",
                "from java import jclass\n" +
                "PluginCell = jclass('com.exteragram.messenger.plugins.ui.components.PluginCell')\n" +
                "PluginCellDelegate = jclass('com.exteragram.messenger.plugins.ui.components.PluginCellDelegate')\n" +
                "InstallPluginBottomSheet = jclass('com.exteragram.messenger.plugins.ui.components.InstallPluginBottomSheet')\n");
        shims.put("com/exteragram/messenger/plugins/ui/components/templates/__init__.py",
                "from java import jclass\n" +
                "UniversalFragment = jclass('com.exteragram.messenger.plugins.ui.components.templates.UniversalFragment')\n" +
                "UniversalFrameLayout = jclass('com.exteragram.messenger.plugins.ui.components.templates.UniversalFrameLayout')\n" +
                "UniversalView = jclass('com.exteragram.messenger.plugins.ui.components.templates.UniversalView')\n");
        shims.put("com/exteragram/messenger/plugins/utils/__init__.py",
                "from java import jclass\n" +
                "ClassProxy = jclass('com.exteragram.messenger.plugins.utils.ClassProxy')\n" +
                "ClassAliases = jclass('app.exteraless.plugins.ClassAliases')\n");
        shims.put("app/__init__.py", "");
        shims.put("app/exteraless/__init__.py", "");
        shims.put("app/exteraless/plugins/__init__.py",
                "from java import jclass\n" +
                "PythonBridge = jclass('app.exteraless.plugins.PythonBridge')\n" +
                "PluginLog = jclass('app.exteraless.plugins.PluginLog')\n" +
                "PluginPermissions = jclass('app.exteraless.plugins.PluginPermissions')\n");

        try {
            for (Map.Entry<String, String> entry : shims.entrySet()) {
                writeCompatShim(entry.getKey(), entry.getValue());
            }
            return true;
        } catch (Throwable t) {
            FileLog.e("Failed to write plugin SDK Python shims", t);
            return false;
        }
    }

    private void writeCompatShim(String relativePath, String content) throws IOException {
        File file = new File(SDK_COMPAT_SHIMS_DIR, relativePath);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Failed to create shim parent dir: " + parent);
        }
        try (FileOutputStream outputStream = new FileOutputStream(file, false)) {
            outputStream.write(content.getBytes(StandardCharsets.UTF_8));
            outputStream.flush();
        }
    }

    private List<String> installPluginDependencies(String pluginId, Plugin pluginMetadata, PipController.InstallerDelegate delegate,
                                                    String expectedSha256) throws Exception {
        List<String> paths = resolveDependencyPaths(pluginId, pluginMetadata, delegate);
        if (delegate != null && delegate.isCancelled()) {
            throw new PipController.InstallationCancelledException();
        }
        // Resolving/downloading can take time. Recheck before attaching dependency paths.
        verifyPluginHash(getInstalledPluginPath(pluginId), expectedSha256);
        activatePluginDependencies(pluginId, paths);
        return paths;
    }

    private void preparePluginDependencies(String pluginId, Plugin pluginMetadata, PipController.InstallerDelegate delegate) throws Exception {
        checkDependencyPaths(pluginId, resolveDependencyPaths(pluginId, pluginMetadata, delegate));
    }

    private List<String> resolveDependencyPaths(String pluginId, Plugin pluginMetadata, PipController.InstallerDelegate delegate) throws Exception {
        List<String> requirements = pluginMetadata != null ? pluginMetadata.getRequirements() : null;
        return PipController.INSTANCE.installDependencies(requirements, pluginId, delegate);
    }

    private Map<String, Set<String>> checkDependencyPaths(String pluginId, List<String> paths) throws Exception {
        Map<String, Set<String>> pathModules = new LinkedHashMap<>();
        for (String path : paths) {
            File directory = new File(path).getCanonicalFile();
            if (!directory.isDirectory()) {
                throw new IOException("Dependency directory is missing: " + path);
            }
            pathModules.put(directory.getAbsolutePath(), topLevelModuleNames(directory));
        }
        Set<String> sdkModules = topLevelModuleNames(SDK_DIR);
        for (Map.Entry<String, Set<String>> entry : pathModules.entrySet()) {
            if (entry.getValue().contains(pluginId)) {
                throw new Exception("Dependency " + new File(entry.getKey()).getName()
                        + " provides a module with the same name as plugin '" + pluginId + "'.");
            }
            Set<String> intersect = new java.util.HashSet<>(entry.getValue());
            intersect.retainAll(sdkModules);
            if (!intersect.isEmpty()) {
                throw new Exception("Dependency " + new File(entry.getKey()).getName() + " of " + pluginId
                        + " provides " + intersect + ", which would replace the plugins SDK module of the same name.");
            }
        }
        return pathModules;
    }

    private void activatePluginDependencies(String pluginId, List<String> paths) throws Exception {
        Map<String, Set<String>> pathModules = checkDependencyPaths(pluginId, paths);
        boolean inUpdate = PipController.INSTANCE.isPluginUpdateInProgress(pluginId);
        if (inUpdate) {
            for (Map.Entry<String, Set<String>> dependency : pathModules.entrySet()) {
                for (String module : dependency.getValue()) {
                    if (pluginInstances.containsKey(module) || getPluginsController().isPluginActive(module)) {
                        throw new Exception("Dependency of '" + pluginId + "' would shadow enabled plugin '" + module + "'.");
                    }
                }
                File packageDir = new File(dependency.getKey()).getParentFile();
                for (Map.Entry<String, List<String>> owner : pluginDependencyPaths.entrySet()) {
                    if (pluginId.equals(owner.getKey())) {
                        continue;
                    }
                    for (String activePath : owner.getValue()) {
                        if (!dependency.getKey().equals(activePath)
                                && packageDir.equals(new File(activePath).getParentFile())) {
                            throw new Exception("Dependency " + packageDir.getName() + " of '" + pluginId
                                    + "' conflicts with the version in use by '" + owner.getKey() + "'.");
                        }
                    }
                }
            }
        }
        List<String> canonicalPaths = new ArrayList<>(pathModules.keySet());
        pluginDependencyPaths.put(pluginId, canonicalPaths);
        boolean attached = false;
        try {
            if (!inUpdate) {
                for (Map.Entry<String, Set<String>> entry : pathModules.entrySet()) {
                    disableShadowedPlugins(pluginId, new File(entry.getKey()).getName(), entry.getValue());
                }
            }
            if (!canonicalPaths.isEmpty()) {
                Python python = getPython();
                PyObject sysPath = python == null ? null : python.getModule("sys").get("path");
                if (sysPath == null) {
                    throw new IllegalStateException("Python import path is unavailable");
                }
                for (int i = canonicalPaths.size() - 1; i >= 0; i--) {
                    String path = canonicalPaths.get(i);
                    // Existing owners keep their relative search precedence.
                    if (insertedDependencyPaths.contains(path) && sysPath.callAttr("__contains__", path).toBoolean()) {
                        continue;
                    }
                    insertedDependencyPaths.add(path);
                    removeFromSysPath(sysPath, path);
                    sysPath.callAttr("insert", 0, path);
                }
            }
            attached = true;
        } finally {
            if (!attached) {
                pluginDependencyPaths.remove(pluginId);
            }
            pruneDependencyPaths();
        }
    }

    private void disableShadowedPlugins(String pluginId, String dependencyName, Set<String> providedModules) {
        for (String moduleName : providedModules) {
            if (TextUtils.equals(moduleName, pluginId)) {
                continue;
            }
            if (new File(getPluginsController().pluginsDir, moduleName + ".py").exists()
                    || getPluginDir(moduleName) != null && getPluginDir(moduleName).isDirectory()) {
                FileLog.w("Disabling plugin '" + moduleName + "' because " + dependencyName
                        + " of " + pluginId + " provides a module with the same name.");
                unloadPlugin(moduleName);
                getPluginsController().preferences.edit().putBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + moduleName, false).apply();
                Plugin plugin = getPluginsController().plugins.get(moduleName);
                if (plugin != null) {
                    plugin.setError(new Exception("Plugin id '" + moduleName + "' is disabled because "
                            + dependencyName + " of " + pluginId + " provides a module with the same name."));
                }
            }
        }
    }

    private static final String PRUNE_DEPENDENCY_IMPORTS = """
            import importlib, os, sys

            def prune_dependency_imports(roots):
                roots = tuple(roots)
                prefixes = tuple(root + os.sep for root in roots)

                def under_stale_root(path):
                    if not isinstance(path, str) or not os.path.isabs(path):
                        return False
                    path = os.path.realpath(path)
                    return path in roots or path.startswith(prefixes)

                # Inspect namespace package portions before changing their search path.
                stale_modules = []
                for name, module in list(sys.modules.items()):
                    if not isinstance(name, str) or not isinstance(module, type(sys)):
                        continue
                    attrs = vars(module)
                    try:
                        origin = attrs.get('__file__')
                        if origin is None:
                            locations = tuple(attrs.get('__path__', ()))
                            stale = bool(locations) and all(map(under_stale_root, locations))
                        else:
                            stale = under_stale_root(origin)
                    except (OSError, TypeError, ValueError):
                        continue
                    if stale:
                        stale_modules.append((name, module))

                sys.path[:] = [path for path in sys.path if not under_stale_root(path)]
                for path in list(sys.path_importer_cache):
                    if under_stale_root(path):
                        sys.path_importer_cache.pop(path, None)
                for name, module in stale_modules:
                    if sys.modules.get(name) is module:
                        sys.modules.pop(name, None)
                        parent_name, _, child = name.rpartition('.')
                        parent = sys.modules.get(parent_name)
                        if isinstance(parent, type(sys)) and vars(parent).get(child) is module:
                            vars(parent).pop(child, None)
                importlib.invalidate_caches()
            """;

    private void pruneDependencyPaths() {
        if (insertedDependencyPaths.isEmpty() || python == null) {
            return;
        }
        Set<String> stale = new java.util.LinkedHashSet<>(insertedDependencyPaths);
        for (List<String> paths : pluginDependencyPaths.values()) {
            stale.removeAll(paths);
        }
        if (stale.isEmpty()) {
            return;
        }
        try {
            PyObject builtins = python.getBuiltins();
            PyObject namespace = builtins.callAttr("dict");
            builtins.callAttr("exec", PRUNE_DEPENDENCY_IMPORTS, namespace);
            PyObject roots = builtins.callAttr("list");
            for (String path : stale) {
                roots.callAttr("append", path);
            }
            namespace.callAttr("__getitem__", "prune_dependency_imports").call(roots);
            insertedDependencyPaths.removeAll(stale);
        } catch (PyException e) {
            FileLog.e("Failed to prune plugin dependency paths", e);
        }
    }

    private void removePluginPathsFromSysPath() {
        pluginDependencyPaths.clear();
        pruneDependencyPaths();
        Python python = this.python;
        if (python == null) {
            return;
        }
        try {
            PyObject sysPath = python.getModule("sys").get("path");
            if (sysPath != null) {
                removeFromSysPath(sysPath, getPluginsController().pluginsDir.getAbsolutePath());
            }
        } catch (PyException e) {
            FileLog.e("Failed to remove plugin paths from sys.path", e);
        }
    }

    private void removeFromSysPath(PyObject sysPath, String path) {
        while (sysPath.callAttr("__contains__", path).toBoolean()) {
            sysPath.callAttr("remove", path);
        }
    }

    private void refreshImportCaches(String pluginId, File moduleDir) {
        Python python = this.python;
        if (python == null) {
            return;
        }
        try {
            PyObject sys = python.getModule("sys");
            PyObject sysModules = sys.get("modules");
            if (sysModules != null) {
                evictPluginModule(sysModules, pluginId, moduleDir);
            }
            PyObject pathImporterCache = sys.get("path_importer_cache");
            if (moduleDir != null && pathImporterCache != null) {
                pathImporterCache.callAttr("pop", moduleDir.getAbsolutePath(), null);
            }
            python.getModule("importlib").callAttr("invalidate_caches");
        } catch (PyException e) {
            FileLog.e("Failed to refresh import caches for plugin " + pluginId, e);
        }
    }

    private void evictPluginModule(PyObject sysModules, String pluginId, File moduleDir) {
        if (sysModules == null) {
            return;
        }
        PyObject module = sysModules.callAttr("get", pluginId);
        if (module == null) {
            return;
        }
        PyObject fileObj = module.get("__file__");
        String file = fileObj != null ? fileObj.toString() : null;
        String expected = null;
        if (moduleDir != null) {
            expected = canonicalPathOrNull(new File(moduleDir, pluginId + ".py").getAbsolutePath());
        }
        if (expected == null || !TextUtils.equals(canonicalPathOrNull(file), expected)) {
            FileLog.w("Skipping eviction of plugin module " + pluginId + " loaded from "
                    + file + " (expected " + expected + ")");
            return;
        }
        sysModules.callAttr("pop", pluginId, null);
    }

    private static Set<String> topLevelModuleNames(File dir) {
        Set<String> names = new java.util.HashSet<>();
        if (dir == null || !dir.isDirectory()) {
            return names;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return names;
        }
        for (File file : files) {
            String name = file.getName();
            if (name.endsWith(".py")) {
                names.add(name.substring(0, name.length() - 3));
            } else if (name.endsWith(".so")) {
                String base = name.substring(0, name.length() - 3);
                int dot = base.indexOf('.');
                names.add(dot > 0 ? base.substring(0, dot) : base);
            } else if (file.isDirectory() && new File(file, "__init__.py").exists()) {
                names.add(name);
            }
        }
        return names;
    }

    private static String canonicalPathOrNull(String path) {
        if (TextUtils.isEmpty(path)) {
            return null;
        }
        try {
            return new File(path).getCanonicalPath();
        } catch (IOException e) {
            return null;
        }
    }

    private void installSdkArchive(File archiveFile, boolean fromApk) throws IOException {
        File sdkDir = SDK_DIR;
        if (sdkDir == null) {
            throw new IOException("Python SDK directory is not initialized");
        }
        File tempDir = new File(sdkDir.getParentFile(), "plugins-sdk.tmp");
        try {
            try (InputStream inputStream = new FileInputStream(archiveFile)) {
                extractSdkStream(inputStream, tempDir);
            }
            if (!isSdkDirValid(tempDir)) {
                throw new IOException("Python SDK archive unpacked with missing required files");
            }
            deleteRecursive(sdkDir);
            if (!tempDir.renameTo(sdkDir) && !sdkDir.exists()) {
                throw new IOException("Failed to move unpacked Python SDK into place");
            }
            Updater.setBuildFromApk(fromApk);
        } finally {
            deleteRecursive(tempDir);
            if (!sdkDir.exists() && !sdkDir.mkdirs()) {
                FileLog.e("Failed to create plugin SDK dir: " + sdkDir);
            }
        }
    }

    private void extractSdkStream(InputStream inputStream, File targetDir) throws IOException {
        String targetCanonicalPath = targetDir.getCanonicalPath();
        long maxTotalUncompressedSize = 2147483648L;
        int maxEntries = 100000;
        long maxSingleFileSize = 536870912L;
        long maxCompressionRatio = 500L;
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw new IOException("Failed to create extraction dir: " + targetDir);
        }
        try (java.util.zip.ZipInputStream zipInputStream = new java.util.zip.ZipInputStream(inputStream)) {
            java.util.zip.ZipEntry entry;
            byte[] buffer = new byte[8192];
            long totalUncompressedSize = 0L;
            int entries = 0;
            while ((entry = zipInputStream.getNextEntry()) != null) {
                entries++;
                if (entries > maxEntries) {
                    throw new IOException("Python SDK archive has too many entries");
                }
                long size = entry.getSize();
                long compressedSize = entry.getCompressedSize();
                if (size > maxSingleFileSize || (compressedSize > 0 && size / compressedSize > maxCompressionRatio)) {
                    throw new IOException("Unsafe Python SDK archive entry: " + entry.getName());
                }
                totalUncompressedSize += size;
                if (totalUncompressedSize > maxTotalUncompressedSize) {
                    throw new IOException("Python SDK archive is too large");
                }
                File outFile = new File(targetDir, entry.getName());
                if (!outFile.getCanonicalPath().startsWith(targetCanonicalPath)) {
                    throw new IOException("Unsafe Python SDK archive entry path: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    //noinspection ResultOfMethodCallIgnored
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        parent.mkdirs();
                    }
                    try (FileOutputStream outputStream = new FileOutputStream(outFile, false)) {
                        int read;
                        while ((read = zipInputStream.read(buffer)) != -1) {
                            outputStream.write(buffer, 0, read);
                        }
                        outputStream.flush();
                    }
                }
                zipInputStream.closeEntry();
            }
        }
    }

    private static String readStreamFully(InputStream inputStream, long maxBytes) throws IOException {
        StringBuilder builder = new StringBuilder();
        byte[] buffer = new byte[8192];
        long total = 0L;
        int read;
        while ((read = inputStream.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new IOException("Stream exceeds maximum allowed size");
            }
            builder.append(new String(buffer, 0, read, StandardCharsets.UTF_8));
        }
        return builder.toString();
    }

    private void deleteRecursive(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        File[] files = file.listFiles();
        if (files != null) {
            for (File child : files) {
                deleteRecursive(child);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    @Override
    public void checkDevServer() {
        if (ExteraConfig.pluginsSafeMode) {
            return;
        }
        if (ExteraConfig.pluginsDevMode) {
            runDevServer();
        } else {
            stopDevServer();
        }
    }

    private void runDevServer() {
        if (getPython() == null) {
            return;
        }
        if (devServerClass != null) {
            stopDevServer();
        }
        try {
            PyObject klass = getPython().getModule(PluginsConstants.DevServer.MODULE).get(PluginsConstants.DevServer.CLASS);
            devServerClass = klass;
            if (klass != null) {
                klass.callAttr(PluginsConstants.DevServer.START_SERVER);
                FileLog.d("Dev server started successfully.");
            }
        } catch (Throwable t) {
            FileLog.e("Failed to initialize dev server", t);
            devServerClass = null;
        }
    }

    private void stopDevServer() {
        if (devServerClass == null) {
            return;
        }
        try {
            devServerClass.callAttr(PluginsConstants.DevServer.STOP_SERVER);
            FileLog.d("Dev server stopped successfully.");
        } catch (Throwable t) {
            FileLog.e("Failed to stop dev server", t);
        } finally {
            devServerClass = null;
        }
    }

    @Override
    public void shutdown(Runnable runnable) {
        if (python == null) {
            if (runnable != null) {
                runnable.run();
            }
            return;
        }
        try {
            stopDevServer();
            for (String pluginId : new ArrayList<>(pluginInstances.keySet())) {
                unloadPlugin(pluginId);
            }
            if (debuggerListener != null) {
                debuggerListener.close();
                debuggerListener = null;
            }
            pluginInstances.clear();
            settingsCache.clear();
            try {
                python.getModule("elyxcore._importer").callAttr("reset");
            } catch (Throwable t) {
                FileLog.e("Failed to reset the Elyx importer", t);
            }
            synchronized (this) {
                removePluginPathsFromSysPath();
                python = null;
                basePluginClass = null;
                accountHookDispatcher = null;
                sdkInitialized = false;
            }
            FileLog.d("Python plugin engine shut down.");
        } catch (Exception e) {
            FileLog.e(e);
        }
        if (runnable != null) {
            runnable.run();
        }
    }

    public void loadPlugins(Runnable runnable) {
        PluginsController.runOnPluginsQueue(() -> {
            boolean completionPosted = false;
            try {
                if (!ExteraConfig.pluginsEngine) {
                    return;
                }
                Python python = getPython();
                if (python == null || !sdkInitialized) {
                    return;
                }
                long loadStart = System.currentTimeMillis();
                PyObject sys = python.getModule("sys");
                PyObject path = sys.get("path");
                if (path != null) {
                    path.callAttr("append", getPluginsController().pluginsDir.getAbsolutePath());
                }

                java.util.ArrayList<File> files = new java.util.ArrayList<>();
                File[] entries = getPluginsController().pluginsDir.listFiles();
                if (entries == null) {
                    return;
                }
                for (File entry : entries) {
                    if (entry.getName().startsWith(".") || entry.getName().equals("__pycache__")) {
                        continue;
                    }
                    if (entry.isDirectory()) {
                        if (isPluginDirectory(entry)) {
                            files.add(entry);
                        }
                    } else if (entry.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".py")) {
                        files.add(entry);
                    } else if (PluginArchiveHelper.isZip(entry)) {
                        // An archive left by an older install: unpack it in place so its
                        // assets/requirements survive the upgrade to the directory format.
                        File dir = new File(getPluginsController().pluginsDir, pluginIdFor(entry));
                        if (!dir.exists()) {
                            PluginArchiveHelper.Unpacked unpacked = PluginArchiveHelper.unpackArchive(entry, dir);
                            if (unpacked != null && unpacked.isValid()) {
                                // Dex-only archives are handled by the DEX engine.
                                if (unpacked.mainFile != null) {
                                    files.add(unpacked.dir);
                                }
                                deleteFileIfExists(entry);
                            } else {
                                PluginArchiveHelper.deleteRecursive(dir);
                            }
                        }
                    }
                }

                // Phase 1: validate + register every plugin (fast, no import) so the
                // list appears immediately; the slow import/on_plugin_load happens in
                // phase 2 on this same background queue.
                java.util.LinkedHashMap<String, File> validFiles = new java.util.LinkedHashMap<>();
                for (File file : files) {
                    String pluginId = pluginIdFor(file);
                    PluginsController.PluginValidationResult validationResult = null;
                    try {
                        validationResult = validatePlugin(file);
                        if (validationResult.error != null) {
                            throw new Exception(validationResult.error);
                        }
                        Plugin plugin = validationResult.plugin;
                        plugin.setEnabled(false);
                        pluginId = plugin.getId();
                        if (file.isDirectory() && !file.getName().equals(pluginId)) {
                            File canonical = new File(getPluginsController().pluginsDir, pluginId);
                            if (!canonical.exists() && file.renameTo(canonical)) {
                                file = canonical;
                            }
                        } else if (file.isFile() && !file.getName().equals(pluginId + ".py")) {
                            File canonical = new File(getPluginsController().pluginsDir, pluginId + ".py");
                            if (!canonical.exists() && file.renameTo(canonical)) {
                                file = canonical;
                            }
                        }
                        getPluginsController().plugins.put(pluginId, plugin);
                        validFiles.put(pluginId, file);
                    } catch (Throwable t) {
                        FileLog.e("Failed to validate plugin " + file.getName() + ". Reason: " + t.getMessage(), t);
                        Plugin plugin = validationResult != null ? validationResult.plugin : null;
                        if (plugin == null) {
                            plugin = new Plugin(pluginId, pluginId);
                            plugin.setAuthor(LocaleController.getString(R.string.PluginNoAuthor));
                            plugin.setVersion("1.0");
                            plugin.setEngine(PluginsConstants.PYTHON);
                        }
                        plugin.setError(t);
                        plugin.setEnabled(false);
                        getPluginsController().plugins.put(pluginId, plugin);
                    }
                }
                getPluginsController().notifyPluginsChanged();
                FileLog.d("loadPlugins: registered " + files.size() + " plugins in " + (System.currentTimeMillis() - loadStart) + "ms (loading in background)");

                // Release the toggle immediately: the list is already populated
                // with every plugin (enabled=false). Import + on_plugin_load
                // continue below on this same queue, notifying per-plugin.
                if (runnable != null) {
                    completionPosted = true;
                    AndroidUtilities.runOnUIThread(runnable);
                }

                // Phase 2: import + on_plugin_load (slow) for each plugin, notifying
                // per-plugin so the list state updates as each one finishes.
                for (Map.Entry<String, File> valid : validFiles.entrySet()) {
                    String pluginId = valid.getKey();
                    File file = valid.getValue();
                    long pluginStart = System.currentTimeMillis();
                    try {
                        loadPlugin(pluginId, file.getAbsolutePath(), getPluginsController().plugins.get(pluginId), null, true);
                        FileLog.d("loadPlugins: loaded '" + pluginId + "' in " + (System.currentTimeMillis() - pluginStart) + "ms");
                    } catch (Throwable t) {
                        FileLog.e("Failed to load plugin " + file.getName() + ". Reason: " + t.getMessage(), t);
                        Plugin plugin = getPluginsController().plugins.get(pluginId);
                        if (plugin != null) {
                            plugin.setError(t);
                            plugin.setEnabled(false);
                        }
                    }
                }
                getPluginsController().notifyPluginsChanged();
                FileLog.d("loadPlugins: loaded " + files.size() + " plugins in " + (System.currentTimeMillis() - loadStart) + "ms");

                int enabledCount = 0;
                for (Plugin plugin : getPluginsController().plugins.values()) {
                    if (plugin.isEnabled() && !plugin.hasError()) {
                        enabledCount++;
                    }
                }
                FileLog.d("Python plugin system initialized. Total: " + getPluginsController().plugins.size() + ", Enabled: " + enabledCount);
            } catch (Throwable e) {
                FileLog.e("Failed to setup Python environment for plugins", e);
            } finally {
                getPluginsController().notifyPluginsChanged();
                if (!completionPosted && runnable != null) {
                    AndroidUtilities.runOnUIThread(runnable);
                }
            }
        });
    }

    public void loadPlugin(String pluginId, String filePath) throws Exception {
        loadPlugin(pluginId, filePath, null);
    }

    public void loadPlugin(String pluginId, String filePath, Plugin plugin) throws Exception {
        loadPlugin(pluginId, filePath, plugin, null);
    }

    public void loadPlugin(String pluginId, String filePath, Plugin plugin, PipController.InstallerDelegate dependencyDelegate) throws Exception {
        loadPlugin(pluginId, filePath, plugin, dependencyDelegate, true);
    }

    public void loadPlugin(String pluginId, String filePath, Plugin plugin, PipController.InstallerDelegate dependencyDelegate, boolean notifyPlugins) throws Exception {
        boolean shouldEnable = getPluginsController().preferences.getBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId, false);
        try {
            loadPlugin(pluginId, filePath, plugin, dependencyDelegate, shouldEnable, dependencyDelegate != null, null);
        } catch (Throwable t) {
            cleanUpFailedLoad(pluginId, t);
            throw t;
        }
        if (notifyPlugins && shouldEnable && !ExteraConfig.pluginsSafeMode) {
            getPluginsController().notifyPluginsChanged();
        }
    }

    private void loadPlugin(String pluginId, String filePath, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                            boolean shouldEnable, boolean prepareDependencies, List<String> dependencyPaths) throws Exception {
        loadPlugin(pluginId, filePath, plugin, dependencyDelegate, shouldEnable, prepareDependencies, dependencyPaths, null);
    }

    private void loadPlugin(String pluginId, String filePath, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                            boolean shouldEnable, boolean prepareDependencies, List<String> dependencyPaths,
                            String expectedSha256) throws Exception {
        File file = new File(filePath);
        if (!file.exists() || (!file.isFile() && !file.isDirectory())) {
            throw new Exception("Plugin file not found: " + filePath);
        }
        if (plugin == null) {
            PluginsController.PluginValidationResult validationResult = validatePlugin(file);
            if (validationResult == null || validationResult.error != null || validationResult.plugin == null) {
                throw new IOException(validationResult != null && validationResult.error != null
                        ? validationResult.error : "Cannot validate plugin metadata");
            }
            plugin = validationResult.plugin;
        }
        if (!pluginId.equals(plugin.getId())) {
            throw new Exception(String.format("Plugin ID mismatch. Expected: %s, but found: %s in metadata.", pluginId, plugin.getId()));
        }
        if (pluginInstances.containsKey(pluginId)) {
            unloadPlugin(pluginId);
        }

        plugin.setEnabled(false);
        plugin.setError(null);
        getPluginsController().plugins.put(pluginId, plugin);
        // The staged file was checked before replacement. Recheck the actual target
        // even in safe mode, and before any dependency preparation or activation.
        verifyPluginHash(file, expectedSha256);
        if (dependencyDelegate != null && dependencyDelegate.isCancelled()) {
            throw new PipController.InstallationCancelledException();
        }
        if (ExteraConfig.pluginsSafeMode) {
            return;
        }
        if (shouldEnable) {
            enablePlugin(pluginId, plugin, dependencyDelegate, dependencyPaths, expectedSha256);
        } else if (prepareDependencies) {
            preparePluginDependencies(pluginId, plugin, dependencyDelegate);
            verifyPluginHash(file, expectedSha256);
        }
    }

    private void createPluginInstance(String pluginId, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                                      List<String> dependencyPaths, String expectedSha256) throws Exception {
        File directory = getPluginDir(pluginId);
        if (directory != null && directory.isDirectory()) {
            createDirectoryPluginInstance(pluginId, plugin, dependencyDelegate, dependencyPaths, expectedSha256);
        } else {
            createFilePluginInstance(pluginId, plugin, dependencyDelegate, dependencyPaths, expectedSha256);
        }
    }

    private void createFilePluginInstance(String pluginId, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                                          List<String> dependencyPaths, String expectedSha256) throws Exception {
        try {
            File target = new File(getPluginsController().pluginsDir, pluginId + ".py");
            verifyPluginHash(target, expectedSha256);
            if (dependencyPaths != null) {
                activatePluginDependencies(pluginId, dependencyPaths);
            } else {
                installPluginDependencies(pluginId, plugin, dependencyDelegate, expectedSha256);
            }
            if (dependencyDelegate != null && dependencyDelegate.isCancelled()) {
                throw new PipController.InstallationCancelledException();
            }
            // Dependencies can take time to download; check the target again immediately
            // before importing plugin code. This is integrity checking, not a sandbox.
            verifyPluginHash(target, expectedSha256);
            refreshImportCaches(pluginId, target.getParentFile());
            Python python = getPython();
            if (python == null) {
                throw new Exception("Failed to import plugin module: " + pluginId);
            }
            PyObject module = python.getModule(pluginId);
            if (module == null) {
                throw new Exception("Failed to import plugin module: " + pluginId);
            }
            PyObject moduleFile = module.get("__file__");
            String file = moduleFile != null ? moduleFile.toString() : null;
            String expectedFile = canonicalPathOrNull(new File(getPluginsController().pluginsDir, pluginId + ".py").getAbsolutePath());
            if (expectedFile == null || !expectedFile.equals(canonicalPathOrNull(file))) {
                throw new Exception("Plugin module '" + pluginId + "' was loaded from a different location ("
                        + file + "). Make sure your plugin id matches the plugin file name.");
            }
            PyObject pluginClass = findPluginClass(module, pluginId, target, null);
            boolean legacy = false;
            if (pluginClass == null) {
                try {
                    pluginClass = getPython().getModule("legacy_plugin_adapter").callAttr("find_legacy_class", module);
                    legacy = pluginClass != null;
                } catch (Throwable t) {
                    FileLog.e("Legacy plugin class discovery failed for " + pluginId, t);
                }
            }
            if (pluginClass == null) {
                throw new Exception("Could not find a plugin class in " + pluginId + ".py.");
            }
            PyObject instance = instantiatePluginClass(pluginClass, isElyxPluginClass(pluginClass, python),
                    pluginId, target, python, "File plugin " + pluginId + ": ");
            if (legacy) {
                try {
                    instance = getPython().getModule("legacy_plugin_adapter").callAttr("wrap", instance, pluginId);
                } catch (Throwable t) {
                    FileLog.e("Legacy plugin adapter failed for " + pluginId, t);
                }
            }
            applyPluginMetadata(instance, plugin);
            pluginInstances.put(pluginId, instance);
        } catch (PyException e) {
            throw new Exception("Failed to import plugin module: " + e.getMessage(), e);
        }
    }

    /**
     * Loads a directory plugin. The whole plugin tree stays on disk (main module, assets,
     * strings, bundled libraries), and structured Elyx plugins are initialized through
     * elyxcore so {@code from elyx import assets, settings, strings} keeps working.
     */
    private void createDirectoryPluginInstance(String pluginId, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                                               List<String> dependencyPaths, String expectedSha256) throws Exception {
        File dir = getPluginDir(pluginId);
        File mainFile = PluginArchiveHelper.findMain(dir);
        if (mainFile == null) {
            // A failed/interrupted archive install can leave an empty plugin directory while the
            // legacy single-file payload is still there. Fall back instead of aborting activation.
            File legacyPy = new File(getPluginsController().pluginsDir, pluginId + ".py");
            if (legacyPy.isFile()) {
                createFilePluginInstance(pluginId, plugin, dependencyDelegate, dependencyPaths, expectedSha256);
                return;
            }
            File dex = com.exteragram.messenger.plugins.dex.DexPluginsEngine.resolveDexFile(dir);
            if (dex != null || com.exteragram.messenger.plugins.dex.DexPluginsEngine.isDexPayload(
                    new File(getPluginsController().pluginsDir, pluginId + PluginsConstants.PLUGINS_EXT_DEX))) {
                com.exteragram.messenger.plugins.dex.DexPluginsEngine.INSTANCE.setPluginEnabled(pluginId, true, null);
                Python python = getPython();
                if (python != null) {
                    PyObject stub = python.getModule("types").callAttr("SimpleNamespace");
                    stub.put("__hihigram_dex__", true);
                    stub.put("initialized", true);
                    stub.put("enabled", true);
                    stub.put("error_message", (Object) null);
                    pluginInstances.put(pluginId, stub);
                }
                plugin.setEnabled(true);
                plugin.setError(null);
                return;
            }
            throw new Exception("No Python module found in plugin directory: " + pluginId);
        }
        try {
            verifyPluginHash(dir, expectedSha256);
            if (dependencyPaths != null) {
                activatePluginDependencies(pluginId, dependencyPaths);
            } else {
                installPluginDependencies(pluginId, plugin, dependencyDelegate, expectedSha256);
            }
            if (dependencyDelegate != null && dependencyDelegate.isCancelled()) {
                throw new PipController.InstallationCancelledException();
            }
            verifyPluginHash(dir, expectedSha256);
            Python python = getPython();
            if (python == null) {
                throw new Exception("Failed to import plugin module: " + pluginId);
            }
            unloadElyxPluginModules(pluginId);
            PyObject module = importDirectoryPluginModule(pluginId, dir, mainFile);
            // Explicit entry hints live in the declared metadata (metadata.json / metainfo.yaml),
            // not in the Python docstring. Read them before scanning the module namespace.
            Map<String, String> declaredMetadata = readDeclaredMetadata(dir);
            PyObject pluginClass = findPluginClass(module, pluginId, mainFile, declaredMetadata);
            boolean legacy = false;
            if (pluginClass == null) {
                try {
                    pluginClass = python.getModule("legacy_plugin_adapter").callAttr("find_legacy_class", module);
                    legacy = pluginClass != null;
                } catch (Throwable t) {
                    FileLog.e("Legacy plugin class discovery failed for " + pluginId, t);
                }
            }
            if (pluginClass == null) {
                // __init__.py may export a ready instance (`plugin = MyPlugin()`) or a
                // factory (`create_plugin()`) instead of a class; use it before failing.
                PyObject prebuilt = findPluginInstance(module, pluginId, dir, python);
                if (prebuilt != null) {
                    registerElyxPluginRoot(pluginId, dir, prebuilt);
                    applyPluginMetadata(prebuilt, plugin);
                    pluginInstances.put(pluginId, prebuilt);
                    return;
                }
                throw new Exception("Could not find a plugin class in " + mainFile.getName() + ".");
            }
            PyObject instance;
            // "elyx" is only true for a real ElyxPlugin subclass: only those accept init(engine, path).
            // "needsIdPath" also covers duck-typed classes whose __init__ requires (id, path).
            boolean elyx = isTrueElyxPluginClass(pluginClass, python);
            boolean needsIdPath = isElyxPluginClass(pluginClass, python);
            if (needsIdPath) {
                instance = instantiatePluginClass(pluginClass, true, pluginId, dir, python,
                        "Directory plugin " + pluginId + ": ");
                if (elyx) {
                    try {
                        PyObject elyxEngine = python.getModule("elyxcore._plugin_engine")
                                .callAttr("ElyxEngine").callAttr("getInstance");
                        if (instance.containsKey("init")) {
                            instance.callAttr("init", elyxEngine, dir.getAbsolutePath());
                        }
                    } catch (Throwable t) {
                        FileLog.e("Elyx init failed for " + pluginId + " (" + describePyClass(pluginClass) + ")", t);
                    }
                }
            } else {
                instance = instantiatePluginClass(pluginClass, false, pluginId, dir, python,
                        "Directory plugin " + pluginId + ": ");
                if (legacy) {
                    try {
                        instance = python.getModule("legacy_plugin_adapter").callAttr("wrap", instance, pluginId);
                    } catch (Throwable t) {
                        FileLog.e("Legacy plugin adapter failed for " + pluginId, t);
                    }
                }
            }
            registerElyxPluginRoot(pluginId, dir, needsIdPath ? instance : createElyxEnvironmentPlaceholder(pluginId, dir));
            applyPluginMetadata(instance, plugin);
            pluginInstances.put(pluginId, instance);
        } catch (PyException e) {
            throw new Exception("Failed to import plugin module: " + e.getMessage(), e);
        }
    }

    /**
     * Last-resort discovery for plugins whose {@code __init__.py} exports an instance or a
     * factory instead of a class. Only objects that really are (or create) a plugin runtime
     * object are accepted; arbitrary module values are ignored.
     */
    private PyObject findPluginInstance(PyObject module, String pluginId, File dir, Python python) {
        if (module == null || python == null) {
            return null;
        }
        String tag = "Plugin instance discovery [" + pluginId + "]: ";
        PyObject builtins = python.getBuiltins();
        PyObject typeClass = builtins.get(PluginsConstants.Settings.TYPE);
        try {
            PyObject dict = module.get("__dict__");
            if (dict != null) {
                for (Map.Entry<PyObject, PyObject> entry : dict.asMap().entrySet()) {
                    PyObject value = entry.getValue();
                    if (value == null) {
                        continue;
                    }
                    try {
                        if (builtins.callAttr("isinstance", value, typeClass).toBoolean()) {
                            continue; // classes are handled by findPluginClass
                        }
                    } catch (Throwable ignored) {
                        continue;
                    }
                    if (isPluginRuntimeObject(value, python, tag)) {
                        FileLog.d(tag + "using module-level instance '" + pyToString(entry.getKey()) + "'");
                        return value;
                    }
                }
            }
        } catch (Throwable t) {
            FileLog.e(tag + "cannot scan module instances", t);
        }
        String[] factories = {"create_plugin", "get_plugin", "plugin_factory", "make_plugin"};
        for (String factoryName : factories) {
            PyObject factory = module.get(factoryName);
            if (factory == null) {
                continue;
            }
            try {
                if (!builtins.callAttr("callable", factory).toBoolean()) {
                    continue;
                }
                PyObject created = null;
                try {
                    created = factory.call(dir.getAbsolutePath());
                } catch (Throwable ignored) {
                    // try the no-arg form below
                }
                if (created == null) {
                    created = factory.call();
                }
                if (created != null && isPluginRuntimeObject(created, python, tag)) {
                    FileLog.d(tag + "factory '" + factoryName + "' created a plugin instance");
                    return created;
                }
            } catch (Throwable t) {
                FileLog.e(tag + "factory '" + factoryName + "' failed", t);
            }
        }
        return null;
    }

    private boolean isPluginRuntimeObject(PyObject value, Python python, String tag) {
        if (value == null || python == null) {
            return false;
        }
        try {
            PyObject builtins = python.getBuiltins();
            if (builtins.callAttr("isinstance", value, builtins.get(PluginsConstants.Settings.TYPE)).toBoolean()) {
                return false;
            }
            if (basePluginClass != null
                    && builtins.callAttr("isinstance", value, basePluginClass).toBoolean()) {
                return true;
            }
            PyObject elyxClass = loadElyxPluginClass(python, tag);
            return elyxClass != null
                    && builtins.callAttr("isinstance", value, elyxClass).toBoolean();
        } catch (Throwable t) {
            return false;
        }
    }

    private void applyPluginMetadata(PyObject instance, Plugin plugin) {
        instance.put("id", plugin.getId());
        instance.put("name", plugin.getName());
        instance.put("description", plugin.getDescription());
        instance.put("author", plugin.getAuthor());
        instance.put("version", plugin.getVersion());
        instance.put("icon", plugin.getIcon());
        instance.put("min_version", plugin.getMinVersion());
        instance.put("app_version", plugin.getAppVersion());
        instance.put("sdk_version", plugin.getSdkVersion());
        instance.put("requirements", plugin.getRequirements());
        instance.put("enabled", false);
        instance.put("initialized", false);
        instance.put("error_message", (Object) null);
    }

    /**
     * Whether the class must be constructed with (pluginId, path) instead of no args. True for real
     * ElyxPlugin subclasses and for duck-typed classes whose __init__ needs at least two positional
     * arguments. The signature check is best-effort; instantiation itself has a safe retry chain.
     */
    private boolean isElyxPluginClass(PyObject pluginClass, Python python) {
        if (pluginClass == null || python == null) {
            return false;
        }
        return isTrueElyxPluginClass(pluginClass, python) || classRequiresIdAndPath(pluginClass, python);
    }

    /** True only for actual elyxcore._plugin.ElyxPlugin subclasses (they accept init(engine, path)). */
    private static boolean isTrueElyxPluginClass(PyObject pluginClass, Python python) {
        if (pluginClass == null || python == null) {
            return false;
        }
        try {
            PyObject elyxClass = python.getModule("elyxcore._plugin").get("ElyxPlugin");
            return elyxClass != null && python.getBuiltins()
                    .callAttr("issubclass", pluginClass, elyxClass).toBoolean();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Inspects the Python constructor. Returns true when it requires (pluginId, path). */
    private static boolean classRequiresIdAndPath(PyObject cls, Python python) {
        if (cls == null || python == null) {
            return false;
        }
        try {
            PyObject inspect = python.getModule("inspect");
            PyObject signature = inspect.callAttr("signature", cls);
            PyObject parameters = signature.get("parameters");
            if (parameters == null) {
                return false;
            }
            PyObject parameter = inspect.get("Parameter");
            PyObject empty = parameter.get("empty");
            PyObject positionalOnly = parameter.get("POSITIONAL_ONLY");
            PyObject positionalOrKeyword = parameter.get("POSITIONAL_OR_KEYWORD");
            int required = 0;
            int index = 0;
            for (Map.Entry<PyObject, PyObject> entry : parameters.asMap().entrySet()) {
                if (index++ == 0) {
                    continue; // self / cls
                }
                PyObject param = entry.getValue();
                PyObject kind = param.get("kind");
                boolean positional = (positionalOnly != null && pyIdentity(kind, python) == pyIdentity(positionalOnly, python))
                        || (positionalOrKeyword != null && pyIdentity(kind, python) == pyIdentity(positionalOrKeyword, python));
                if (!positional) {
                    continue;
                }
                PyObject defaultValue = param.get("default");
                if (defaultValue == null || pyIdentity(defaultValue, python) == pyIdentity(empty, python)) {
                    required++;
                }
            }
            FileLog.d("Plugin constructor " + describePyClass(cls) + " requires " + required
                    + " positional argument(s) beyond self");
            return required >= 2;
        } catch (Throwable t) {
            FileLog.e("Could not inspect constructor of " + describePyClass(cls), t);
            return false;
        }
    }

    /**
     * Constructs a plugin instance. Introspection decides the first form, but a TypeError always
     * falls through to the other forms so an unusual __init__ cannot abort activation.
     */
    private PyObject instantiatePluginClass(PyObject pluginClass, boolean preferArgs, String pluginId,
                                            File dir, Python python, String tag) throws Exception {
        String path = dir != null ? dir.getAbsolutePath() : "";
        String cls = describePyClass(pluginClass);
        if (preferArgs) {
            try {
                FileLog.d(tag + "Instantiating " + cls + " with (pluginId, path)");
                return pluginClass.call(pluginId, path);
            } catch (Throwable first) {
                if (!isTypeError(first)) {
                    throw wrapInstantiationError(first);
                }
                FileLog.e(tag + "(pluginId, path) failed for " + cls + "; trying no-arg", first);
                try {
                    return pluginClass.call();
                } catch (Throwable second) {
                    if (!isTypeError(second)) {
                        throw wrapInstantiationError(second);
                    }
                    FileLog.e(tag + "no-arg failed for " + cls + "; trying (pluginId)", second);
                    return pluginClass.call(pluginId);
                }
            }
        }
        try {
            FileLog.d(tag + "Instantiating " + cls + " with no args");
            return pluginClass.call();
        } catch (Throwable first) {
            if (!isTypeError(first)) {
                throw wrapInstantiationError(first);
            }
            FileLog.e(tag + "no-arg failed for " + cls + "; trying (pluginId, path)", first);
            try {
                return pluginClass.call(pluginId, path);
            } catch (Throwable second) {
                if (!isTypeError(second)) {
                    throw wrapInstantiationError(second);
                }
                FileLog.e(tag + "(pluginId, path) failed for " + cls + "; trying (pluginId)", second);
                return pluginClass.call(pluginId);
            }
        }
    }

    private static boolean isTypeError(Throwable t) {
        if (t == null) {
            return false;
        }
        String message = t.getMessage() != null ? t.getMessage() : t.toString();
        return message != null && message.contains("TypeError");
    }

    private static Exception wrapInstantiationError(Throwable t) {
        return t instanceof Exception ? (Exception) t : new RuntimeException(t);
    }

    /**
     * Imports {@code main.py} of a directory plugin under a per-plugin namespace
     * ({@code elyx_plugins.<id>}) so equally named modules of different plugins cannot
     * collide. Relative imports resolve against the plugin root.
     */
    private PyObject importDirectoryPluginModule(String pluginId, File dir, File mainFile) throws Exception {
        Python python = getPython();
        if (python == null) {
            throw new Exception("Python interpreter is not initialized");
        }
        registerElyxPluginRoot(pluginId, dir, createElyxEnvironmentPlaceholder(pluginId, dir));
        PyObject modules = python.getModule("sys").get("modules");
        String moduleName = "elyx_plugins." + pluginId;
        ensureNamespacePackage(modules, "elyx_plugins", getPluginsController().pluginsDir.getAbsolutePath());
        PyObject importlibUtil = python.getModule("importlib.util");
        PyObject submoduleLocations = python.getBuiltins().callAttr("list");
        submoduleLocations.callAttr("append", dir.getAbsolutePath());
        File mainParent = mainFile.getParentFile();
        if (mainParent != null && !mainParent.getAbsolutePath().equals(dir.getAbsolutePath())) {
            // Archives frequently wrap sources in a single folder; relative imports
            // must resolve next to the main module as well as at the plugin root.
            submoduleLocations.callAttr("append", mainParent.getAbsolutePath());
        }
        PyObject spec = importlibUtil.callAttr("spec_from_file_location", moduleName, mainFile.getAbsolutePath(),
                new com.chaquo.python.Kwarg("submodule_search_locations", submoduleLocations));
        if (spec == null) {
            throw new Exception("Cannot create module spec for " + mainFile);
        }
        PyObject module = importlibUtil.callAttr("module_from_spec", spec);
        module.put("__plugin_id__", pluginId);
        modules.callAttr("__setitem__", moduleName, module);
        // get(), not callAttr(): "loader" is an attribute holding a SourceFileLoader object,
        // and callAttr() would try to call it ("'SourceFileLoader' object is not callable").
        PyObject loader = spec.get("loader");
        loader.callAttr("exec_module", module);
        return module;
    }

    /**
     * ElyxPlugin instance used while the plugin module is still importing: {@code from elyx import
     * assets} at module level resolves its environment from the plugin path before the real class
     * exists. It is replaced by the real instance once the plugin is instantiated.
     */
    private PyObject createElyxEnvironmentPlaceholder(String pluginId, File dir) {
        try {
            Python python = getPython();
            if (python == null) {
                return null;
            }
            return python.getModule("elyxcore._plugin").callAttr("ElyxPlugin", pluginId, dir.getAbsolutePath());
        } catch (Throwable t) {
            FileLog.e("Failed to create Elyx environment placeholder for " + pluginId, t);
            return null;
        }
    }

    private void ensureNamespacePackage(PyObject modules, String name, String path) {        if (modules.callAttr("__contains__", name).toBoolean()) {
            return;
        }
        Python python = getPython();
        PyObject module = python.getModule("types").callAttr("ModuleType", name);
        PyObject pathList = python.getBuiltins().callAttr("list");
        pathList.callAttr("append", path);
        module.put("__path__", pathList);
        module.put("__package__", name);
        modules.callAttr("__setitem__", name, module);
    }

    private void registerElyxPluginRoot(String pluginId, File dir, PyObject instance) {
        Python python = getPython();
        if (python == null) {
            return;
        }
        try {
            PyObject importerModule = python.getModule("elyxcore._importer");
            importerModule.callAttr("setup");
            PyObject importer = importerModule.get("importer");
            if (importer != null) {
                importer.callAttr("register_plugin", pluginId, dir.getAbsolutePath(), instance);
            }
            // Public namespace: ElyxPlugins.<id> and import <id> resolve to this tree.
            importerModule.callAttr("register_plugin_id", pluginId, dir.getAbsolutePath());
        } catch (Throwable t) {
            FileLog.e("Failed to register Elyx plugin root for " + pluginId, t);
        }
    }

    private void unloadElyxPluginModules(String pluginId) {
        Python python = getPython();
        if (python == null) {
            return;
        }
        try {
            PyObject importerModule = python.getModule("elyxcore._importer");
            if (importerModule != null) {
                importerModule.callAttr("unload_plugin", pluginId);
                importerModule.callAttr("unregister_plugin_id", pluginId);
            }
        } catch (Throwable t) {
            FileLog.e("Failed to unload Elyx plugin modules for " + pluginId, t);
        }
    }

    private static String pluginIdFor(File file) {
        String name = file.getName();
        if (file.isDirectory()) {
            return name;
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /**
     * Finds the class the host should instantiate for a plugin module.
     *
     * <p>exteraless/Elyx plugins ship layouts the SDK helper alone cannot see: a plain class with
     * lifecycle methods, an ElyxPlugin subclass that is not a BasePlugin, an {@code __init__.py}
     * that re-exports the class from a differently named submodule, and classes only reachable
     * through {@code __all__} or a lazy module attribute. Discovery therefore runs in stages:</p>
     * <ol>
     *   <li>SDK {@code BasePlugin._findPluginClass} (most-derived class declared in the module);</li>
     *   <li>scan the module namespace, {@code __all__} and every imported submodule of the plugin
     *       package for BasePlugin subclasses, ElyxPlugin subclasses and duck-typed classes;</li>
     *   <li>explicit metadata hint, then name matches, then most-derived/lifecycle fallback.</li>
     * </ol>
     * SDK/internal classes are never candidates, so importing e.g. {@code ElyxPlugin} can never
     * make the host instantiate it by accident. Every stage logs what was found and why a class
     * was accepted or rejected, so the caller's "Could not find a plugin class" error is explainable.
     */
    private PyObject findPluginClass(PyObject module, String pluginId, File mainFile,
                                     Map<String, String> metadata) {
        Python python = getPython();
        String moduleName = module != null ? pyToString(module.get("__name__")) : null;
        String tag = "Plugin class discovery [" + (pluginId != null ? pluginId : moduleName) + "]: ";
        if (module == null || python == null) {
            FileLog.e(tag + "No module or Python runtime available; cannot discover a plugin class");
            return null;
        }
        if (basePluginClass == null) {
            FileLog.d(tag + "BasePlugin is not loaded; continuing with Elyx/duck-typed discovery only");
        }
        PyObject builtins = python.getBuiltins();
        PyObject typeClass = builtins.get(PluginsConstants.Settings.TYPE);
        PyObject elyxClass = loadElyxPluginClass(python, tag);

        // 1. Preferred: the SDK helper (most-derived class declared in this module itself).
        try {
            if (basePluginClass != null && basePluginClass.containsKey("_findPluginClass")) {
                PyObject sdkClass = basePluginClass.callAttr("_findPluginClass", module);
                if (sdkClass == null) {
                    FileLog.d(tag + "SDK found no declared plugin class; scanning re-exports/submodules");
                } else if (isInternalClass(sdkClass, elyxClass, builtins, python, tag)) {
                    FileLog.d(tag + "SDK returned internal class " + describePyClass(sdkClass) + "; ignoring it");
                } else if (isUsablePluginClass(sdkClass, python)) {
                    FileLog.d(tag + "SDK selected " + describePyClass(sdkClass) + " (declared in this module)");
                    return sdkClass;
                } else {
                    FileLog.d(tag + "SDK returned " + describePyClass(sdkClass) + " which is not usable");
                }
            } else {
                FileLog.d(tag + "SDK has no _findPluginClass; scanning module namespace");
            }
        } catch (Throwable t) {
            FileLog.e(tag + "SDK _findPluginClass failed; scanning module namespace", t);
        }

        // 2. Collect candidates from the main module, its __all__, and every imported submodule
        //    of this plugin (the class may be re-exported from a differently named submodule).
        final List<PyObject> candidates = new ArrayList<>();
        final Map<Long, List<String>> names = new java.util.LinkedHashMap<>();
        final Set<Long> seen = new java.util.HashSet<>();
        final Map<Long, Integer> kinds = new HashMap<>();
        final Map<Long, Integer> lifecycleCounts = new HashMap<>();
        final Map<String, PyObject> modules = new LinkedHashMap<>();
        enqueueModule(modules, module, moduleName, tag);
        collectImportedSubmodules(modules, pluginId, moduleName, python, tag);
        for (Map.Entry<String, PyObject> moduleEntry : modules.entrySet()) {
            scanModule(moduleEntry.getValue(), moduleEntry.getKey(), pluginId, builtins, typeClass,
                    elyxClass, python, candidates, names, seen, kinds, lifecycleCounts, tag);
        }
        if (candidates.isEmpty()) {
            FileLog.e(tag + "No plugin class found in " + moduleName + " after scanning " + modules.size()
                    + " module(s) and their __all__ entries: no BasePlugin subclass, ElyxPlugin subclass"
                    + " or duck-typed plugin class passed validation. Modules: " + modules.keySet());
            return null;
        }
        FileLog.d(tag + "Collected " + candidates.size() + " candidate(s) from " + modules.size()
                + " module(s): " + describeCandidates(candidates, kinds, lifecycleCounts, python));

        // 3. An explicit class/entry hint in metadata wins over heuristics.
        String hint = metadataClassHint(metadata);
        String hintKey = normalizeClassKey(hint);
        if (!hintKey.isEmpty()) {
            List<PyObject> hintMatches = new ArrayList<>();
            for (PyObject candidate : candidates) {
                if (nameMatches(candidate, hintKey, names, python)) {
                    hintMatches.add(candidate);
                }
            }
            if (hintMatches.size() == 1) {
                FileLog.d(tag + "Metadata hint '" + hint + "' selected " + describePyClass(hintMatches.get(0)));
                return hintMatches.get(0);
            }
            FileLog.e(tag + "Metadata hint '" + hint + "' matched " + hintMatches.size()
                    + " candidates; ignoring the hint");
        }

        // 4. Prefer a class whose name matches the plugin module/folder name or the main file name.
        //    Matching is case-insensitive and ignores snake_case/CamelCase separators and any
        //    leading dotted path ("package.HeaderlyM3e").
        List<String> expectedNames = new ArrayList<>();
        addExpectedName(expectedNames, pluginId);
        String mainName = fileModuleName(mainFile);
        addExpectedName(expectedNames, mainName);
        addExpectedName(expectedNames, moduleName);
        // externaleSS archives conventionally keep the entry class in main.py / Main.py, while
        // structured plugins may use __init__.py; accept "main" as a last, low-priority hint.
        addExpectedName(expectedNames, "main");
        FileLog.d(tag + "Name match candidates: " + expectedNames);
        for (String expected : expectedNames) {
            List<PyObject> matches = new ArrayList<>();
            for (PyObject candidate : candidates) {
                if (nameMatches(candidate, expected, names, python)) {
                    matches.add(candidate);
                }
            }
            if (matches.size() == 1) {
                FileLog.d(tag + "Name '" + expected + "' selected " + describePyClass(matches.get(0)));
                return matches.get(0);
            }
            if (matches.size() > 1) {
                FileLog.d(tag + "Name '" + expected + "' matched " + matches.size() + " classes; continuing");
            }
        }

        // 5. No name matched: keep the most-derived classes. A plugin may declare an intermediate
        //    base plus one implementation; equally derived classes stay ambiguous and are refused.
        List<PyObject> mostDerived = new ArrayList<>();
        for (PyObject candidate : candidates) {
            boolean hasDerivedSibling = false;
            for (PyObject other : candidates) {
                if (pyIdentity(candidate, python) == pyIdentity(other, python)) {
                    continue;
                }
                try {
                    if (python.getBuiltins().callAttr("issubclass", other, candidate).toBoolean()) {
                        hasDerivedSibling = true;
                        break;
                    }
                } catch (Throwable ignored) {
                }
            }
            if (!hasDerivedSibling) {
                mostDerived.add(candidate);
            }
        }
        List<PyObject> finalCandidates = mostDerived.isEmpty() ? candidates : mostDerived;
        FileLog.d(tag + "Most-derived fallback pool (" + finalCandidates.size() + "): "
                + describeCandidates(finalCandidates, kinds, lifecycleCounts, python));

        // Prefer an actual BasePlugin candidate over duck-typed ones. When only non-SDK classes
        // remain, prefer the one exposing the most lifecycle methods (Elyx/duck-typed plugins).
        boolean hasBasePlugin = false;
        int bestLifecycle = -1;
        for (PyObject candidate : finalCandidates) {
            Integer kind = kinds.get(pyIdentity(candidate, python));
            Integer lifecycle = lifecycleCounts.get(pyIdentity(candidate, python));
            if (kind != null && kind == PLUGIN_CLASS_KIND_BASE) {
                hasBasePlugin = true;
            } else if (lifecycle != null && lifecycle > bestLifecycle) {
                bestLifecycle = lifecycle;
            }
        }
        if (!hasBasePlugin && bestLifecycle > 0) {
            List<PyObject> richest = new ArrayList<>();
            for (PyObject candidate : finalCandidates) {
                Integer lifecycle = lifecycleCounts.get(pyIdentity(candidate, python));
                if (lifecycle != null && lifecycle == bestLifecycle) {
                    richest.add(candidate);
                }
            }
            FileLog.d(tag + "Lifecycle preference (" + bestLifecycle + " methods) narrowed to "
                    + describeCandidates(richest, kinds, lifecycleCounts, python));
            finalCandidates = richest;
        }
        if (finalCandidates.size() == 1) {
            FileLog.d(tag + "Fallback selected " + describePyClass(finalCandidates.get(0)));
            return finalCandidates.get(0);
        }
        FileLog.e(tag + "Ambiguous plugin classes (" + describeCandidates(finalCandidates, kinds,
                lifecycleCounts, python) + ") in " + moduleName
                + "; refusing to instantiate an arbitrary class");
        return null;
    }

    /** Loads the Elyx base class once so every candidate can be checked against it. */
    private PyObject loadElyxPluginClass(Python python, String tag) {
        try {
            PyObject elyxClass = python.getModule("elyxcore._plugin").get("ElyxPlugin");
            if (elyxClass == null) {
                FileLog.d(tag + "elyxcore._plugin.ElyxPlugin is not available; Elyx checks skipped");
            }
            return elyxClass;
        } catch (Throwable t) {
            FileLog.e(tag + "Could not load ElyxPlugin for subclass checks", t);
            return null;
        }
    }

    /** Adds the module to the scan queue, keyed by its Python __name__. */
    private static void enqueueModule(Map<String, PyObject> modules, PyObject module,
                                      String fallbackName, String tag) {
        if (module == null) {
            return;
        }
        String name = pyToString(module.get("__name__"));
        if (TextUtils.isEmpty(name)) {
            name = fallbackName;
        }
        if (TextUtils.isEmpty(name)) {
            name = "module@" + System.identityHashCode(module);
        }
        if (!modules.containsKey(name)) {
            modules.put(name, module);
            FileLog.d(tag + "Queued module " + name + " for scanning");
        }
    }

    /**
     * __init__.py frequently re-exports the real class from a submodule. Every submodule imported
     * under elyx_plugins.&lt;id&gt; is registered in sys.modules, so enumerate that prefix here.
     */
    private static void collectImportedSubmodules(Map<String, PyObject> modules, String pluginId,
                                                  String moduleName, Python python, String tag) {
        try {
            PyObject sysModules = python.getModule("sys").get("modules");
            if (sysModules == null) {
                return;
            }
            String prefix = !TextUtils.isEmpty(moduleName) ? moduleName + "." : null;
            String legacyPrefix = !TextUtils.isEmpty(pluginId) ? pluginId + "." : null;
            PyObject moduleType = python.getModule("types").get("ModuleType");
            int added = 0;
            for (Map.Entry<PyObject, PyObject> entry : sysModules.asMap().entrySet()) {
                String key = pyToString(entry.getKey());
                boolean belongs = (prefix != null && key != null && key.startsWith(prefix))
                        || (legacyPrefix != null && key != null && key.startsWith(legacyPrefix));
                if (!belongs) {
                    continue;
                }
                PyObject value = entry.getValue();
                if (value == null || !python.getBuiltins().callAttr("isinstance", value, moduleType).toBoolean()) {
                    continue;
                }
                if (!modules.containsKey(key)) {
                    modules.put(key, value);
                    added++;
                    FileLog.d(tag + "Queued imported submodule " + key);
                }
                if (added >= 64) {
                    FileLog.d(tag + "Submodule scan limit (64) reached for " + moduleName);
                    break;
                }
            }
        } catch (Throwable t) {
            FileLog.e(tag + "Failed to enumerate imported submodules of " + moduleName, t);
        }
    }

    /** Scans one module's namespace plus any names resolved lazily through __all__/__getattr__. */
    private void scanModule(PyObject module, String moduleName, String pluginId, PyObject builtins,
                            PyObject typeClass, PyObject elyxClass, Python python,
                            List<PyObject> candidates, Map<Long, List<String>> names, Set<Long> seen,
                            Map<Long, Integer> kinds, Map<Long, Integer> lifecycleCounts, String tag) {
        try {
            PyObject dict = module.get("__dict__");
            if (dict == null) {
                FileLog.d(tag + "Module " + moduleName + " has no __dict__; skipping");
                return;
            }
            Map<PyObject, PyObject> namespace = dict.asMap();
            Set<String> namespaceNames = new java.util.HashSet<>();
            for (Map.Entry<PyObject, PyObject> entry : namespace.entrySet()) {
                String attributeName = pyToString(entry.getKey());
                if (attributeName != null) {
                    namespaceNames.add(attributeName);
                }
                considerCandidate(entry.getValue(), attributeName, moduleName, pluginId, builtins,
                        typeClass, elyxClass, python, candidates, names, seen, kinds, lifecycleCounts, tag);
            }
            PyObject all = module.get("__all__");
            if (all != null) {
                for (PyObject export : all.asList()) {
                    String exportName = pyToString(export);
                    if (exportName == null || namespaceNames.contains(exportName)) {
                        continue;
                    }
                    // __all__ may name a lazily resolved attribute provided by module __getattr__.
                    try {
                        considerCandidate(module.get(exportName), exportName, moduleName, pluginId,
                                builtins, typeClass, elyxClass, python, candidates, names, seen,
                                kinds, lifecycleCounts, tag);
                    } catch (Throwable t) {
                        FileLog.e(tag + "Could not resolve __all__ entry " + exportName + " in "
                                + moduleName, t);
                    }
                }
            }
        } catch (Throwable t) {
            FileLog.e(tag + "Failed to scan module " + moduleName, t);
        }
    }

    /**
     * Accepts SDK subclasses, ElyxPlugin subclasses and duck-typed plugin classes, but only when
     * they are defined by this plugin and are not SDK/internal classes.
     */
    private void considerCandidate(PyObject value, String attributeName, String moduleName,
                                   String pluginId, PyObject builtins, PyObject typeClass,
                                   PyObject elyxClass, Python python, List<PyObject> candidates,
                                   Map<Long, List<String>> names, Set<Long> seen,
                                   Map<Long, Integer> kinds, Map<Long, Integer> lifecycleCounts,
                                   String tag) {
        if (value == null) {
            return;
        }
        long id;
        try {
            if (!builtins.callAttr("isinstance", value, typeClass).toBoolean()) {
                return;
            }
            id = pyIdentity(value, python);
        } catch (Throwable t) {
            return; // not a class at all
        }
        if (isInternalClass(value, elyxClass, builtins, python, tag)) {
            FileLog.d(tag + "Rejected " + attributeName + " (" + describePyClass(value)
                    + "): internal/SDK class");
            return;
        }
        String definingModule = pyToString(value.get("__module__"));
        if (!belongsToPlugin(definingModule, moduleName, pluginId)) {
            FileLog.d(tag + "Rejected " + attributeName + " (" + describePyClass(value)
                    + "): defined outside the plugin package (" + definingModule + ")");
            return;
        }

        int kind = -1;
        try {
            if (basePluginClass != null && builtins.callAttr("issubclass", value, basePluginClass).toBoolean()) {
                kind = PLUGIN_CLASS_KIND_BASE;
            }
        } catch (Throwable ignored) {
        }
        boolean elyxSubclass = false;
        try {
            if (elyxClass != null && builtins.callAttr("issubclass", value, elyxClass).toBoolean()) {
                elyxSubclass = true;
                if (kind < PLUGIN_CLASS_KIND_ELYX) {
                    kind = PLUGIN_CLASS_KIND_ELYX;
                }
            }
        } catch (Throwable ignored) {
        }
        int lifecycle = lifecycleMethodCount(value, python);
        if (kind < 0 && (elyxSubclass || lifecycle > 0 || hasPluginIdentity(value, python))) {
            kind = PLUGIN_CLASS_KIND_DUCK;
        }
        if (kind < 0) {
            FileLog.d(tag + "Rejected " + attributeName + " (" + describePyClass(value)
                    + "): not a BasePlugin/ElyxPlugin subclass and no lifecycle methods or plugin metadata");
            return;
        }

        if (seen.add(id)) {
            candidates.add(value);
            names.put(id, new ArrayList<String>());
            kinds.put(id, kind);
            lifecycleCounts.put(id, lifecycle);
            FileLog.d(tag + "Candidate " + attributeName + " -> " + describePyClass(value)
                    + " [kind=" + kindName(kind) + ", lifecycleMethods=" + lifecycle
                    + ", definedIn=" + definingModule + "]");
        } else {
            // The same class may be reachable through several aliases; keep the strongest
            // classification seen for it (aliases can expose different MRO/lifecycle views).
            Integer previousKind = kinds.get(id);
            if (previousKind != null && kind > previousKind) {
                kinds.put(id, kind);
            }
            Integer previousLifecycle = lifecycleCounts.get(id);
            if (previousLifecycle != null && lifecycle > previousLifecycle) {
                lifecycleCounts.put(id, lifecycle);
            }
        }
        List<String> aliases = names.get(id);
        if (aliases != null && attributeName != null && !aliases.contains(attributeName)) {
            aliases.add(attributeName);
        }
    }

    /** Counts the lifecycle methods a (possibly duck-typed) class exposes. */
    private static int lifecycleMethodCount(PyObject cls, Python python) {
        int count = 0;
        for (String method : PLUGIN_LIFECYCLE_METHODS) {
            try {
                if (python.getBuiltins().callAttr("hasattr", cls, method).toBoolean()) {
                    count++;
                }
            } catch (Throwable ignored) {
            }
        }
        return count;
    }

    /** Duck-typed classes often declare plugin_id/id and name as class attributes. */
    private static boolean hasPluginIdentity(PyObject cls, Python python) {
        try {
            PyObject builtins = python.getBuiltins();
            boolean hasId = builtins.callAttr("hasattr", cls, "plugin_id").toBoolean()
                    || builtins.callAttr("hasattr", cls, "id").toBoolean();
            return hasId && builtins.callAttr("hasattr", cls, "name").toBoolean();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Never hand SDK/internal classes to the host, even if a plugin re-exports them. */
    private boolean isInternalClass(PyObject cls, PyObject elyxClass, PyObject builtins, Python python,
                                    String tag) {
        if (cls == null) {
            return true;
        }
        try {
            if (!builtins.callAttr("isinstance", cls, builtins.get(PluginsConstants.Settings.TYPE)).toBoolean()) {
                return true;
            }
        } catch (Throwable t) {
            return true;
        }
        long id = pyIdentity(cls, python);
        if (basePluginClass != null && id == pyIdentity(basePluginClass, python)) {
            return true;
        }
        if (elyxClass != null && id == pyIdentity(elyxClass, python)) {
            return true;
        }
        String definingModule = pyToString(cls.get("__module__"));
        return isForbiddenModule(definingModule);
    }

    private static boolean isForbiddenModule(String definingModule) {
        if (TextUtils.isEmpty(definingModule)) {
            return false;
        }
        String name = definingModule.trim();
        for (String prefix : INTERNAL_PYTHON_MODULES) {
            if (name.equals(prefix) || name.startsWith(prefix + ".")) {
                return true;
            }
        }
        return false;
    }

    private static String kindName(int kind) {
        switch (kind) {
            case PLUGIN_CLASS_KIND_BASE:
                return "BasePlugin";
            case PLUGIN_CLASS_KIND_ELYX:
                return "ElyxPlugin";
            case PLUGIN_CLASS_KIND_DUCK:
                return "duck-typed";
            default:
                return "unknown";
        }
    }

    private static String describeCandidates(List<PyObject> candidates, Map<Long, Integer> kinds,
                                             Map<Long, Integer> lifecycleCounts, Python python) {
        StringBuilder result = new StringBuilder();
        for (PyObject candidate : candidates) {
            if (result.length() > 0) {
                result.append(", ");
            }
            long id = pyIdentity(candidate, python);
            Integer kind = kinds.get(id);
            Integer lifecycle = lifecycleCounts.get(id);
            result.append(describePyClass(candidate)).append('{')
                    .append(kindName(kind == null ? -1 : kind))
                    .append(", lifecycle=").append(lifecycle == null ? 0 : lifecycle)
                    .append('}');
        }
        return result.toString();
    }

    private boolean isUsablePluginClass(PyObject cls, Python python) {
        if (cls == null || basePluginClass == null || python == null) {
            return false;
        }
        try {
            PyObject builtins = python.getBuiltins();
            if (!builtins.callAttr("isinstance", cls, builtins.get(PluginsConstants.Settings.TYPE)).toBoolean()) {
                return false;
            }
            if (!builtins.callAttr("issubclass", cls, basePluginClass).toBoolean()) {
                return false;
            }
            return pyIdentity(cls, python) != pyIdentity(basePluginClass, python);
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean belongsToPlugin(String definingModule, String moduleName, String pluginId) {
        if (TextUtils.isEmpty(definingModule)) {
            return false;
        }
        if (!TextUtils.isEmpty(moduleName)
                && (definingModule.equals(moduleName) || definingModule.startsWith(moduleName + "."))) {
            return true;
        }
        return !TextUtils.isEmpty(pluginId)
                && (definingModule.equals(pluginId) || definingModule.startsWith(pluginId + "."));
    }

    private static boolean nameMatches(PyObject candidate, String expected,
                                       Map<Long, List<String>> names, Python python) {
        if (TextUtils.isEmpty(expected)) {
            return false;
        }
        if (expected.equals(normalizeClassKey(pyToString(candidate.get("__name__"))))) {
            return true;
        }
        List<String> aliases = names.get(pyIdentity(candidate, python));
        if (aliases != null) {
            for (String alias : aliases) {
                if (expected.equals(normalizeClassKey(alias))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void addExpectedName(List<String> out, String value) {
        String key = normalizeClassKey(value);
        if (!key.isEmpty() && !out.contains(key)) {
            out.add(key);
        }
    }

    /** Normalizes a class/module/file name: last dotted segment, separators removed, lowercased. */
    private static String normalizeClassKey(String value) {
        if (value == null) {
            return "";
        }
        String name = value.trim();
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            name = name.substring(dot + 1);
        }
        StringBuilder normalized = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '_' || c == '-' || c == ' ' || c == '.' || c == '$') {
                continue;
            }
            normalized.append(Character.toLowerCase(c));
        }
        return normalized.toString();
    }

    private static String fileModuleName(File file) {
        if (file == null) {
            return null;
        }
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String pyToString(PyObject object) {
        if (object == null) {
            return null;
        }
        try {
            String value = object.toJava(String.class);
            return value != null ? value : object.toString();
        } catch (Throwable t) {
            return object.toString();
        }
    }

    private static String describePyClass(PyObject cls) {
        String name = pyToString(cls.get("__name__"));
        String moduleName = pyToString(cls.get("__module__"));
        return (moduleName != null ? moduleName + "." : "") + (name != null ? name : cls.toString());
    }

    /** Python-side object identity, so two Java wrappers of the same class compare equal. */
    private static long pyIdentity(PyObject object, Python python) {
        if (object == null) {
            return Long.MIN_VALUE;
        }
        try {
            return python.getBuiltins().callAttr("id", object).toLong();
        } catch (Throwable t) {
            return System.identityHashCode(object);
        }
    }

    /** Looks for an explicit class/entry hint in declared plugin metadata. */
    private static String metadataClassHint(Map<String, String> metadata) {
        if (metadata == null) {
            return null;
        }
        for (Map.Entry<String, String> entry : metadata.entrySet()) {
            String key = entry.getKey() == null ? "" : entry.getKey().trim().toLowerCase(java.util.Locale.ROOT);
            while (key.length() > 4 && key.startsWith("__") && key.endsWith("__")) {
                key = key.substring(2, key.length() - 2);
            }
            if ("class".equals(key) || "class_name".equals(key) || "classname".equals(key)
                    || "plugin_class".equals(key) || "pluginclass".equals(key)
                    || "entry".equals(key) || "entrypoint".equals(key) || "entry_point".equals(key)
                    || "entry_class".equals(key) || "main_class".equals(key)) {
                if (!TextUtils.isEmpty(entry.getValue())) {
                    return entry.getValue().trim();
                }
            }
        }
        return null;
    }

    /** Full teardown: drops the instance and the imported module, so the next enable is a fresh load. */
    public void unloadPlugin(String pluginId) {
        settingsCache.remove(pluginId);
        PyObject instance = pluginInstances.get(pluginId);
        if (instance != null && PyObjectUtils.getBoolean(instance, "__hihigram_dex__", false)) {
            com.exteragram.messenger.plugins.dex.DexPluginsEngine.INSTANCE.setPluginEnabled(pluginId, false, null);
        }
        pluginInstances.remove(pluginId);
        Plugin plugin = getPluginsController().plugins.get(pluginId);
        if (plugin != null) {
            plugin.setEnabled(false);
        }
        try {
            if (instance != null && PyObjectUtils.getBoolean(instance, "initialized", false)) {
                getPluginsController().watchdog.onPluginExecutionStarted(pluginId);
                try {
                    instance.callAttr(PluginsConstants.ON_PLUGIN_UNLOAD);
                } catch (Throwable t) {
                    FileLog.e("Error during on_plugin_unload for " + pluginId, t);
                } finally {
                    getPluginsController().watchdog.onPluginExecutionFinished(pluginId);
                }
            }
            if (instance != null) {
                instance.put("initialized", false);
                instance.put("enabled", false);
                try {
                    instance.callAttr("_cleanup");
                } catch (Throwable t) {
                    FileLog.e("Error during SDK cleanup for " + pluginId, t);
                }
            }
            deleteStaleBytecode(pluginId);
            if (isDirectoryPlugin(pluginId)) {
                unloadElyxPluginModules(pluginId);
            }
            refreshImportCaches(pluginId, getPluginsController().pluginsDir);
        } catch (PyException e) {
            FileLog.e("Failed to unload plugin " + pluginId, e);
        } finally {
            try {
                getPluginsController().cleanupPlugin(pluginId);
            } finally {
                if (instance != null) {
                    try {
                        instance.close();
                    } catch (Throwable t) {
                        FileLog.e("Failed to close plugin instance " + pluginId, t);
                    }
                }
                pluginDependencyPaths.remove(pluginId);
                pruneDependencyPaths();
            }
        }
    }

    /**
     * Drops the compiled bytecode of a plugin module (pluginsDir/__pycache__/&lt;id&gt;.cpython-*.pyc)
     * so the next import reads the source file again.
     */
    private void deleteStaleBytecode(String pluginId) {
        File pluginsDir = getPluginsController().pluginsDir;
        if (pluginsDir == null) {
            return;
        }
        File pycache = new File(pluginsDir, "__pycache__");
        if (!pycache.exists() || !pycache.isDirectory()) {
            return;
        }
        File[] files = pycache.listFiles();
        if (files == null) {
            return;
        }
        String prefix = pluginId + ".cpython-";
        for (File file : files) {
            if (file.getName().startsWith(prefix)) {
                deleteFileIfExists(file);
                return;
            }
        }
    }

    @Override
    public void setPluginEnabled(String pluginId, boolean enabled, Utilities.Callback<String> callback) {
        setPluginEnabledInternal(pluginId, enabled, callback, true);
    }

    private void setPluginEnabledInternal(String pluginId, boolean enabled, Utilities.Callback<String> callback, boolean notify) {
        String error = null;
        try {
            Plugin plugin = getPluginsController().plugins.get(pluginId);
            if (plugin == null) {
                throw new Exception("Plugin not found: " + pluginId);
            }
            if (enabled && ExteraConfig.pluginsSafeMode) {
                plugin.setError(null);
                plugin.setEnabled(true);
                PyObject instance = pluginInstances.get(pluginId);
                if (instance != null) {
                    instance.put("enabled", true);
                    instance.put("initialized", false);
                    instance.put("error_message", (Object) null);
                }
            } else if (enabled) {
                enablePlugin(pluginId, plugin, null, null);
            } else {
                unloadPlugin(pluginId);
            }
            // Persist the *actual* state. enablePlugin contains lifecycle failures itself and
            // may have disabled this single plugin; do not overwrite that with the requested
            // "enabled" value here.
            getPluginsController().preferences.edit().putBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId, plugin.isEnabled()).apply();
        } catch (Throwable t) {
            FileLog.e("Unexpected error setting enabled state for " + pluginId, t);
            if (enabled) {
                cleanUpFailedLoad(pluginId, t);
                getPluginsController().preferences.edit().putBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId, false).apply();
            }
            error = stackTraceToString(t);
        }
        if (notify) {
            getPluginsController().notifyPluginsChanged();
        }
        if (callback != null) {
            String result = error;
            AndroidUtilities.runOnUIThread(() -> callback.run(result));
        }
    }

    private void enablePlugin(String pluginId, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                              List<String> dependencyPaths) throws Exception {
        enablePlugin(pluginId, plugin, dependencyDelegate, dependencyPaths, null);
    }

    private void enablePlugin(String pluginId, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                              List<String> dependencyPaths, String expectedSha256) throws Exception {
        PyObject instance = pluginInstances.get(pluginId);
        if (instance == null) {
            createPluginInstance(pluginId, plugin, dependencyDelegate, dependencyPaths, expectedSha256);
            instance = pluginInstances.get(pluginId);
            if (instance == null) {
                throw new Exception("Failed to create plugin instance: " + pluginId);
            }
        }
        if (PyObjectUtils.getBoolean(instance, "initialized", false) && !plugin.hasError()) {
            return;
        }
        getPluginsController().cleanupPlugin(pluginId);
        getPluginsController().watchdog.onPluginExecutionStarted(pluginId);
        boolean watchdogFinished = false;
        try {
            // The callback always runs on the plugin *instance* created from the discovered
            // class, never on the imported module object. Calling module-level code through a
            // re-exported alias can shadow globals and surface as misleading errors such as
            // "TypeError: 'module' object is not subscriptable".
            instance.callAttr(PluginsConstants.ON_PLUGIN_LOAD);
        } catch (PyException e) {
            FileLog.e("Error during on_plugin_load for " + pluginId + ": " + e.getMessage(), e);
            // Contain the failure: one plugin's broken lifecycle callback must not abort the
            // activation of the rest of the plugin list. Disable this plugin only, recording
            // the error so the UI can show it, and let the caller continue normally.
            getPluginsController().watchdog.onPluginExecutionFinished(pluginId);
            watchdogFinished = true;
            try {
                cleanUpFailedLoad(pluginId, e);
            } catch (Throwable cleanupError) {
                FileLog.e("Failed to gracefully disable plugin " + pluginId + " after on_plugin_load", cleanupError);
            }
            return;
        } finally {
            if (!watchdogFinished) {
                getPluginsController().watchdog.onPluginExecutionFinished(pluginId);
            }
        }
        instance.put("initialized", true);
        instance.put("error_message", (Object) null);
        instance.put("enabled", true);
        plugin.setError(null);
        plugin.setEnabled(true);
        getPluginsController().loadPluginSettings(pluginId);
    }

    private void cleanUpFailedLoad(String pluginId, Throwable failure) {
        try {
            app.exteraless.plugins.PluginLog.append(pluginId, "E", "load failed: " + failure.getMessage());
        } catch (Throwable ignored) {
        }
        try {
            unloadPlugin(pluginId);
        } catch (Throwable cleanupError) {
            failure.addSuppressed(cleanupError);
        }
        Plugin plugin = getPluginsController().plugins.get(pluginId);
        if (plugin != null) {
            plugin.setError(failure);
            plugin.setEnabled(false);
        }
    }

    public void loadPluginFromFile(String sourceFilePath, Plugin plugin, Utilities.Callback<String> callback) {
        loadPluginFromFile(sourceFilePath, plugin, null, callback);
    }

    public void loadPluginFromFile(String sourceFilePath, Plugin plugin, PipController.InstallerDelegate dependencyDelegate, Utilities.Callback<String> callback) {
        loadPluginFromFile(sourceFilePath, plugin, dependencyDelegate, false, callback);
    }

    public void loadPluginFromFile(String sourceFilePath, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                                   boolean enableAfterInstallation, Utilities.Callback<String> callback) {
        loadPluginFromFile(sourceFilePath, plugin, dependencyDelegate, enableAfterInstallation, null, callback);
    }

    public void loadPluginFromFile(String sourceFilePath, Plugin plugin, PipController.InstallerDelegate dependencyDelegate,
                                   boolean enableAfterInstallation, String expectedSha256, Utilities.Callback<String> callback) {
        PluginsController.runOnPluginsQueue(() -> {
            PluginsController controller = getPluginsController();
            String pluginId = null;
            String enabledKey = null;
            File targetFile = null;
            File stagedFile = null;
            File backupFile = null;
            Plugin previousPlugin = null;
            Plugin resolvedPlugin = null;
            Throwable previousError = null;
            List<String> previousPaths = null;
            PyObject previousSettings = null;
            boolean hadEnabledPreference = false;
            boolean wasEnabled = false;
            boolean wasActive = false;
            boolean dependencyUpdateStarted = false;
            boolean previousUnloaded = false;
            boolean targetReplaced = false;
            String error = null;
            try {
                File directory = controller.pluginsDir;
                stagedFile = File.createTempFile("plugin-", ".tmp", directory);
                copyPluginFile(new File(sourceFilePath), stagedFile);
                final String stagedSha256 = pluginSha256(stagedFile);
                if (expectedSha256 != null && !expectedSha256.equalsIgnoreCase(stagedSha256)) {
                    throw new IOException(PluginStrings.get(R.string.HihigramPluginIntegrityMismatch));
                }
                PluginsController.PluginValidationResult validation = validatePluginFromFile(stagedFile.getAbsolutePath());
                if (validation == null || validation.error != null || validation.plugin == null) {
                    throw new IOException(validation != null && validation.error != null
                            ? validation.error : "Cannot validate plugin metadata");
                }
                resolvedPlugin = validation.plugin;
                pluginId = resolvedPlugin.getId();
                if (plugin != null && !matchesInstallMetadata(plugin, resolvedPlugin)) {
                    throw new IOException(PluginStrings.get(R.string.HihigramPluginMetadataMismatch));
                }
                enabledKey = PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId;
                hadEnabledPreference = controller.preferences.contains(enabledKey);
                wasEnabled = controller.preferences.getBoolean(enabledKey, false);
                targetFile = new File(directory, pluginId + ".py");
                if (dependencyDelegate != null && dependencyDelegate.isCancelled()) {
                    throw new PipController.InstallationCancelledException();
                }

                // Only an installed file may inherit its enabled preference. A preference
                // left behind by a deleted plugin must not opt a new installation in.
                boolean updating = targetFile.isFile();
                boolean shouldEnable = (updating && wasEnabled)
                        || (enableAfterInstallation && !ExteraConfig.pluginsSafeMode);
                if (updating) {
                    previousPlugin = controller.plugins.get(pluginId);
                    wasActive = previousPlugin != null && previousPlugin.isEnabled();
                    previousError = previousPlugin != null ? previousPlugin.getError() : null;
                    previousPaths = pluginDependencyPaths.get(pluginId);
                    if (previousPaths != null) {
                        previousPaths = new ArrayList<>(previousPaths);
                    }
                    if (shouldEnable && !ExteraConfig.pluginsSafeMode) {
                        PyObject settings = getPython().getModule("plugin_settings").callAttr("get_all_settings", pluginId);
                        previousSettings = getPython().getModule("copy").callAttr("deepcopy", settings);
                    }
                    File backup = File.createTempFile(pluginId + "-", ".py.bak", directory);
                    backupFile = backup;
                    copyPluginFile(targetFile, backup);
                }

                PipController.INSTANCE.beginPluginUpdate(pluginId);
                dependencyUpdateStarted = true;
                if (backupFile != null) {
                    previousUnloaded = true;
                    unloadPlugin(pluginId);
                }
                Os.rename(stagedFile.getAbsolutePath(), targetFile.getAbsolutePath());
                targetReplaced = true;
                loadPlugin(pluginId, targetFile.getAbsolutePath(), resolvedPlugin, dependencyDelegate,
                        shouldEnable, true, null, stagedSha256);
                if (dependencyDelegate != null && dependencyDelegate.isCancelled()) {
                    throw new PipController.InstallationCancelledException();
                }
                // Persist false for new installs too, including safe mode and any stale
                // preference from a previously deleted plugin with the same ID. A graceful
                // on_plugin_load failure disables only this plugin, so reflect the real state.
                controller.preferences.edit().putBoolean(enabledKey,
                        shouldEnable && resolvedPlugin.isEnabled()).apply();
                PluginsController.setPluginNew(pluginId, !updating);
                PipController.INSTANCE.finishPluginUpdate(pluginId, true);
                dependencyUpdateStarted = false;
            } catch (Throwable t) {
                boolean cancelled = t instanceof PipController.InstallationCancelledException;
                if (targetReplaced) {
                    cleanUpFailedLoad(pluginId, t);
                }
                if (dependencyUpdateStarted) {
                    try {
                        PipController.INSTANCE.finishPluginUpdate(pluginId, false);
                    } catch (Throwable rollbackError) {
                        t.addSuppressed(rollbackError);
                    }
                }
                if (targetReplaced || previousUnloaded) {
                    restoreEnabledPreference(controller.preferences, enabledKey, hadEnabledPreference, wasEnabled);
                    if (backupFile != null) {
                        if (targetReplaced) {
                            try {
                                Os.rename(backupFile.getAbsolutePath(), targetFile.getAbsolutePath());
                            } catch (Throwable restoreError) {
                                t.addSuppressed(restoreError);
                                FileLog.e("Plugin backup retained at " + backupFile, restoreError);
                                backupFile = null;
                            }
                        }
                        if (previousSettings != null) {
                            try {
                                getPython().getModule("plugin_settings").callAttr("set_all_settings", pluginId, previousSettings);
                            } catch (Throwable restoreError) {
                                t.addSuppressed(restoreError);
                            } finally {
                                settingsCache.remove(pluginId);
                            }
                        }
                        if (backupFile != null) {
                            try {
                                boolean restoreActive = previousPlugin == null ? wasEnabled : wasActive;
                                if (previousPaths == null && restoreActive && !ExteraConfig.pluginsSafeMode) {
                                    previousPaths = PipController.INSTANCE.getRegisteredDependencyPaths(pluginId);
                                }
                                loadPlugin(pluginId, targetFile.getAbsolutePath(), previousPlugin, null, restoreActive, false, previousPaths);
                                if (!restoreActive && previousPlugin != null) {
                                    previousPlugin.setError(previousError);
                                }
                            } catch (Throwable reloadError) {
                                cleanUpFailedLoad(pluginId, reloadError);
                                if (previousPlugin != null) {
                                    previousPlugin.setEnabled(false);
                                    previousPlugin.setError(reloadError);
                                    controller.plugins.put(pluginId, previousPlugin);
                                }
                                t.addSuppressed(reloadError);
                            }
                        } else {
                            // Keep the unverified candidate disabled if the previous source could not be put back.
                            controller.preferences.edit().putBoolean(enabledKey, false).apply();
                        }
                    } else if (cancelled) {
                        controller.plugins.remove(pluginId);
                        deleteFileIfExists(targetFile);
                        controller.clearPluginSettingsPreferences(pluginId);
                    } else {
                        controller.preferences.edit().putBoolean(enabledKey, false).apply();
                        resolvedPlugin.setEnabled(false);
                        resolvedPlugin.setError(t);
                        controller.plugins.put(pluginId, resolvedPlugin);
                    }
                }
                FileLog.e("Failed to install plugin from " + sourceFilePath, t);
                if (cancelled && t.getSuppressed().length == 0) {
                    error = INSTALL_CANCELLED;
                } else if (t instanceof PipController.UnsupportedDependencyException && t.getSuppressed().length == 0) {
                    error = t.getMessage();
                } else {
                    error = stackTraceToString(t);
                }
            } finally {
                if (stagedFile != null) {
                    deleteFileIfExists(stagedFile);
                }
                if (backupFile != null) {
                    deleteFileIfExists(backupFile);
                }
                if (previousSettings != null) {
                    previousSettings.close();
                }
            }
            controller.notifyPluginsChanged();
            if (callback != null) {
                String result = error;
                AndroidUtilities.runOnUIThread(() -> callback.run(result));
            }
        });
    }

    /**
     * Installs an unpacked .elyx/.eaf plugin directory. The whole tree (main module, assets,
     * strings, bundled libraries) replaces any previous version of the same plugin, while the
     * user's settings ({@code plugins/<id>/settings.json} and the legacy
     * {@code plugin_settings_<id>} preferences) and the granted permissions survive.
     */
    public void loadPluginFromArchive(String archiveDir, String archiveSha256, Plugin plugin,
                                      PipController.InstallerDelegate dependencyDelegate,
                                      boolean enableAfterInstallation, Utilities.Callback<String> callback) {
        PluginsController.runOnPluginsQueue(() -> {
            PluginsController controller = getPluginsController();
            File sourceDir = new File(archiveDir);
            String pluginId = null;
            String enabledKey = null;
            File targetDir = null;
            File backupDir = null;
            File legacyFile = null;
            File legacyBackup = null;
            File legacyDex = null;
            File legacyDexBackup = null;
            Map<String, Object> previousSettings = null;
            boolean hadEnabledPreference = false;
            boolean wasEnabled = false;
            boolean wasActive = false;
            boolean targetReplaced = false;
            boolean dependencyUpdateStarted = false;
            boolean previousUnloaded = false;
            Throwable previousError = null;
            Plugin previousPlugin = null;
            String error = null;
            try {
                if (!sourceDir.isDirectory()) {
                    throw new IOException("Plugin archive is missing");
                }
                if (archiveSha256 != null) {
                    String current = PluginArchiveHelper.treeSha256(sourceDir);
                    if (!archiveSha256.equalsIgnoreCase(current)) {
                        throw new IOException(PluginStrings.get(R.string.HihigramPluginIntegrityMismatch));
                    }
                }
                // Runtime settings of the author must never replace the user's own.
                deleteFileIfExists(new File(sourceDir, "settings.json"));
                File mainFile = PluginArchiveHelper.findMain(sourceDir);
                PluginsController.PluginValidationResult validation = validatePluginFromDirectory(sourceDir, mainFile);
                if (validation == null || validation.error != null || validation.plugin == null) {
                    throw new IOException(validation != null && validation.error != null
                            ? validation.error : "Cannot validate plugin metadata");
                }
                Plugin resolvedPlugin = validation.plugin;
                pluginId = resolvedPlugin.getId();
                if (plugin != null && !matchesInstallMetadata(plugin, resolvedPlugin)) {
                    throw new IOException(PluginStrings.get(R.string.HihigramPluginMetadataMismatch));
                }
                enabledKey = PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId;
                hadEnabledPreference = controller.preferences.contains(enabledKey);
                wasEnabled = controller.preferences.getBoolean(enabledKey, false);
                targetDir = getPluginDir(pluginId);
                legacyFile = new File(controller.pluginsDir, pluginId + ".py");
                legacyDex = new File(controller.pluginsDir, pluginId + PluginsConstants.PLUGINS_EXT_DEX);
                boolean updating = targetDir.exists() || legacyFile.isFile() || legacyDex.isFile();
                boolean shouldEnable = (updating && wasEnabled)
                        || (enableAfterInstallation && !ExteraConfig.pluginsSafeMode);
                previousPlugin = controller.plugins.get(pluginId);
                wasActive = previousPlugin != null && previousPlugin.isEnabled();
                previousError = previousPlugin != null ? previousPlugin.getError() : null;
                if (dependencyDelegate != null && dependencyDelegate.isCancelled()) {
                    throw new PipController.InstallationCancelledException();
                }
                if (updating) {
                    previousSettings = new java.util.LinkedHashMap<>();
                    Map<String, ?> stored = getAllPluginSettings(pluginId);
                    if (stored != null) {
                        previousSettings.putAll(stored);
                    }
                    Map<String, Object> legacy = readLegacySettings(pluginId);
                    for (Map.Entry<String, Object> entry : legacy.entrySet()) {
                        previousSettings.putIfAbsent(entry.getKey(), entry.getValue());
                    }
                    backupDir = new File(controller.pluginsDir, "." + pluginId + ".backup");
                    PluginArchiveHelper.deleteRecursive(backupDir);
                    if (targetDir.exists() && !PluginArchiveHelper.copyTree(targetDir, backupDir)) {
                        throw new IOException("Cannot back up the installed plugin");
                    }
                    if (legacyFile.isFile()) {
                        legacyBackup = new File(controller.pluginsDir, "." + pluginId + ".py.backup");
                        copyPluginFile(legacyFile, legacyBackup);
                    }
                    if (legacyDex.isFile()) {
                        legacyDexBackup = new File(controller.pluginsDir, "." + pluginId + ".dex.backup");
                        copyPluginFile(legacyDex, legacyDexBackup);
                    }
                }

                PipController.INSTANCE.beginPluginUpdate(pluginId);
                dependencyUpdateStarted = true;
                if (updating) {
                    previousUnloaded = true;
                    PluginsController.PluginsEngine previousEngine = controller.getPluginEngine(pluginId);
                    if (previousEngine != null && previousEngine != this) {
                        previousEngine.setPluginEnabled(pluginId, false, null);
                    } else {
                        unloadPlugin(pluginId);
                    }
                }
                PluginArchiveHelper.deleteRecursive(targetDir);
                targetReplaced = true;
                if (!PluginArchiveHelper.copyTree(sourceDir, targetDir)) {
                    throw new IOException("Failed to install plugin files");
                }
                if (legacyFile.exists()) {
                    deleteFileIfExists(legacyFile);
                }
                if (legacyDex.exists()) {
                    deleteFileIfExists(legacyDex);
                }
                loadPlugin(pluginId, targetDir.getAbsolutePath(), resolvedPlugin, dependencyDelegate,
                        shouldEnable, true, null, archiveSha256);
                if (dependencyDelegate != null && dependencyDelegate.isCancelled()) {
                    throw new PipController.InstallationCancelledException();
                }
                restorePluginSettings(pluginId, previousSettings);
                // Reflect a graceful on_plugin_load failure instead of persisting the request.
                controller.preferences.edit().putBoolean(enabledKey,
                        shouldEnable && resolvedPlugin.isEnabled()).apply();
                PluginsController.setPluginNew(pluginId, !updating);
                PipController.INSTANCE.finishPluginUpdate(pluginId, true);
                dependencyUpdateStarted = false;
            } catch (Throwable t) {
                boolean cancelled = t instanceof PipController.InstallationCancelledException;
                if (targetReplaced && pluginId != null) {
                    cleanUpFailedLoad(pluginId, t);
                }
                if (dependencyUpdateStarted) {
                    try {
                        PipController.INSTANCE.finishPluginUpdate(pluginId, false);
                    } catch (Throwable rollbackError) {
                        t.addSuppressed(rollbackError);
                    }
                }
                if (pluginId != null && (targetReplaced || previousUnloaded)) {
                    restoreEnabledPreference(controller.preferences, enabledKey, hadEnabledPreference, wasEnabled);
                    PluginArchiveHelper.deleteRecursive(targetDir);
                    if (backupDir != null && backupDir.exists()
                            && PluginArchiveHelper.copyTree(backupDir, targetDir)) {
                        restorePluginSettings(pluginId, previousSettings);
                        try {
                            boolean restoreActive = previousPlugin == null ? wasEnabled : wasActive;
                            boolean restoredDex = previousPlugin != null
                                    && com.exteragram.messenger.plugins.dex.DexPluginsEngine.resolveDexFile(targetDir) != null
                                    && PluginArchiveHelper.findMain(targetDir) == null;
                            if (restoredDex) {
                                controller.plugins.put(pluginId, previousPlugin);
                                com.exteragram.messenger.plugins.dex.DexPluginsEngine.INSTANCE
                                        .setPluginEnabled(pluginId, restoreActive, null);
                            } else {
                                loadPlugin(pluginId, targetDir.getAbsolutePath(), previousPlugin, null, restoreActive, false, null);
                            }
                            if (!restoreActive && previousPlugin != null) {
                                previousPlugin.setError(previousError);
                            }
                        } catch (Throwable reloadError) {
                            cleanUpFailedLoad(pluginId, reloadError);
                            if (previousPlugin != null) {
                                previousPlugin.setEnabled(false);
                                previousPlugin.setError(reloadError);
                                controller.plugins.put(pluginId, previousPlugin);
                            }
                            t.addSuppressed(reloadError);
                        }
                    } else if (legacyBackup != null && legacyBackup.isFile()) {
                        try {
                            copyPluginFile(legacyBackup, legacyFile);
                            restorePluginSettings(pluginId, previousSettings);
                            boolean restoreActive = previousPlugin == null ? wasEnabled : wasActive;
                            loadPlugin(pluginId, legacyFile.getAbsolutePath(), previousPlugin, null, restoreActive, false, null);
                        } catch (Throwable reloadError) {
                            t.addSuppressed(reloadError);
                        }
                    } else if (cancelled) {
                        controller.plugins.remove(pluginId);
                    } else {
                        controller.preferences.edit().putBoolean(enabledKey, false).apply();
                    }
                    if (legacyDexBackup != null && legacyDexBackup.isFile() && legacyDex != null) {
                        try {
                            copyPluginFile(legacyDexBackup, legacyDex);
                            if (previousPlugin != null && wasActive) {
                                controller.plugins.put(pluginId, previousPlugin);
                                com.exteragram.messenger.plugins.dex.DexPluginsEngine.INSTANCE
                                        .setPluginEnabled(pluginId, true, null);
                            }
                        } catch (Throwable restoreError) {
                            t.addSuppressed(restoreError);
                        }
                    }
                }
                FileLog.e("Failed to install plugin archive " + archiveDir, t);
                error = cancelled ? INSTALL_CANCELLED : stackTraceToString(t);
            } finally {
                PluginArchiveHelper.deleteRecursive(backupDir);
                deleteFileIfExists(legacyBackup);
                deleteFileIfExists(legacyDexBackup);
                controller.notifyPluginsChanged();
                if (callback != null) {
                    String result = error;
                    AndroidUtilities.runOnUIThread(() -> callback.run(result));
                }
            }
        });
    }

    /** Values of the legacy {@code plugin_settings_<id>} SharedPreferences file. */
    public Map<String, Object> readLegacySettings(String pluginId) {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        if (TextUtils.isEmpty(pluginId) || ApplicationLoader.applicationContext == null) {
            return result;
        }
        try {
            SharedPreferences legacy = ApplicationLoader.applicationContext.getSharedPreferences(
                    PluginsConstants.SETTINGS_PREFS_PREFIX + pluginId, android.content.Context.MODE_PRIVATE);
            for (Map.Entry<String, ?> entry : legacy.getAll().entrySet()) {
                Object value = entry.getValue();
                if (value instanceof java.util.Set) {
                    // JSON has no set type; keep the values as a list.
                    value = new ArrayList<>((java.util.Set<?>) value);
                }
                result.put(entry.getKey(), value);
            }
        } catch (Throwable t) {
            FileLog.e("Failed to read legacy settings of " + pluginId, t);
        }
        return result;
    }

    private void restorePluginSettings(String pluginId, Map<String, Object> settings) {
        if (settings == null || settings.isEmpty()) {
            return;
        }
        try {
            Python python = getPython();
            if (python == null) {
                return;
            }
            python.getModule("plugin_settings").callAttr("set_all_settings", pluginId, settings);
            settingsCache.remove(pluginId);
            getPluginsController().loadPluginSettings(pluginId);
        } catch (Throwable t) {
            FileLog.e("Failed to restore settings of " + pluginId, t);
        }
    }

    /**
     * Merges the legacy {@code plugin_settings_<id>} preferences into the JSON settings store
     * without dropping the legacy file, so an upgraded plugin keeps every old setting.
     */
    private void migrateLegacyPluginSettings() {
        File pluginsDir = getPluginsController().pluginsDir;
        if (pluginsDir == null) {
            return;
        }
        java.util.Set<String> ids = new java.util.HashSet<>();
        File[] entries = pluginsDir.listFiles();
        if (entries != null) {
            for (File entry : entries) {
                if (entry.isDirectory() && isPluginDirectory(entry)) {
                    ids.add(entry.getName());
                } else if (entry.isFile() && entry.getName().endsWith(".py")) {
                    ids.add(entry.getName().substring(0, entry.getName().length() - 3));
                }
            }
        }
        for (String id : ids) {
            Map<String, Object> legacy = readLegacySettings(id);
            if (legacy.isEmpty()) {
                continue;
            }
            try {
                Python python = getPython();
                if (python == null) {
                    return;
                }
                PyObject store = python.getModule("plugin_settings");
                PyObject existingObject = store.callAttr("get_all_settings", id);
                Map<String, Object> merged = new java.util.LinkedHashMap<>();
                if (existingObject != null) {
                    for (Map.Entry<PyObject, PyObject> entry : existingObject.asMap().entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            merged.put(entry.getKey().toString(), entry.getValue().toJava(Object.class));
                        }
                    }
                }
                boolean changed = false;
                for (Map.Entry<String, Object> entry : legacy.entrySet()) {
                    if (!merged.containsKey(entry.getKey())) {
                        merged.put(entry.getKey(), entry.getValue());
                        changed = true;
                    }
                }
                if (changed) {
                    store.callAttr("set_all_settings", id, merged);
                    FileLog.d("Migrated legacy settings of plugin " + id);
                }
            } catch (Throwable t) {
                FileLog.e("Failed to migrate legacy settings of plugin " + id, t);
            }
        }
    }

    /** Compare the confirmation sheet's metadata with a non-executing parse of the snapshot/stage. */
    public static boolean matchesInstallMetadata(Plugin displayed, Plugin parsed) {
        return displayed != null && parsed != null
                && TextUtils.equals(displayed.getId(), parsed.getId())
                && TextUtils.equals(displayed.getName(), parsed.getName())
                && TextUtils.equals(displayed.getVersion(), parsed.getVersion())
                && TextUtils.equals(displayed.getAuthor(), parsed.getAuthor())
                && TextUtils.equals(displayed.getDescription(), parsed.getDescription())
                && TextUtils.equals(displayed.getPack(), parsed.getPack())
                && displayed.getIndex() == parsed.getIndex()
                && TextUtils.equals(displayed.getAppVersion(), parsed.getAppVersion())
                && TextUtils.equals(displayed.getSdkVersion(), parsed.getSdkVersion())
                && TextUtils.equals(displayed.getMinVersion(), parsed.getMinVersion())
                && displayed.getRequirements().equals(parsed.getRequirements());
    }

    /** Installed plugin payload: a directory for the new format, a .py file for legacy ones. */
    private File getInstalledPluginPath(String pluginId) {
        File dir = getPluginDir(pluginId);
        return dir != null && dir.isDirectory() ? dir : new File(getPluginsController().pluginsDir, pluginId + ".py");
    }

    private static void verifyPluginHash(File file, String expectedSha256) throws Exception {
        if (expectedSha256 != null && !expectedSha256.equalsIgnoreCase(pluginSha256(file))) {
            throw new IOException(PluginStrings.get(R.string.HihigramPluginIntegrityMismatch));
        }
    }

    private static String pluginSha256(File file) throws Exception {
        if (file != null && file.isDirectory()) {
            String hash = PluginArchiveHelper.treeSha256(file);
            if (hash == null) {
                throw new IOException(PluginStrings.get(R.string.HihigramPluginIntegrityMismatch));
            }
            return hash;
        }
        if (!file.isFile() || file.length() > MAX_PLUGIN_FILE_BYTES) {
            throw new IOException(PluginStrings.get(R.string.HihigramPluginIntegrityMismatch));
        }
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int count;
            long total = 0;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > MAX_PLUGIN_FILE_BYTES) {
                    throw new IOException(PluginStrings.get(R.string.HihigramPluginIntegrityMismatch));
                }
                digest.update(buffer, 0, count);
            }
        }
        StringBuilder result = new StringBuilder(64);
        for (byte value : digest.digest()) {
            result.append(Character.forDigit((value & 0xff) >>> 4, 16));
            result.append(Character.forDigit(value & 0xf, 16));
        }
        return result.toString();
    }

    private static void copyPluginFile(File source, File target) throws IOException {
        if (!source.isFile()) {
            throw new IOException("Plugin file not found: " + source);
        }
        if (source.length() > MAX_PLUGIN_FILE_BYTES) {
            throw new IOException(PluginStrings.get(R.string.HihigramPluginAnalysisTooLarge));
        }
        try (FileInputStream input = new FileInputStream(source);
             FileOutputStream output = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int read;
            long total = 0;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_PLUGIN_FILE_BYTES) {
                    throw new IOException(PluginStrings.get(R.string.HihigramPluginAnalysisTooLarge));
                }
                output.write(buffer, 0, read);
            }
            output.getFD().sync();
        }
    }

    private static void restoreEnabledPreference(SharedPreferences preferences, String key, boolean present, boolean enabled) {
        SharedPreferences.Editor edit = preferences.edit();
        if (present) {
            edit.putBoolean(key, enabled);
        } else {
            edit.remove(key);
        }
        edit.apply();
    }

    /** Validates a plugin source: a single file, a directory plugin or an .elyx/.eaf archive. */
    public PluginsController.PluginValidationResult validatePlugin(File source) {
        if (source == null || !source.exists()) {
            FileLog.e("validatePlugin: source not found: " + source);
            return new PluginsController.PluginValidationResult(null, "Plugin file not found.");
        }
        if (source.isDirectory()) {
            return validatePluginFromDirectory(source, PluginArchiveHelper.findMain(source));
        }
        if (PluginArchiveHelper.isZip(source)) {
            File temp = new File(ApplicationLoader.applicationContext.getCacheDir(),
                    "validate_" + System.currentTimeMillis());
            try {
                PluginArchiveHelper.Unpacked unpacked = PluginArchiveHelper.unpackArchive(source, temp);
                if (unpacked == null || unpacked.dir == null || !unpacked.dir.isDirectory()) {
                    FileLog.e("validatePlugin: cannot unpack archive " + source);
                    return new PluginsController.PluginValidationResult(null, "Cannot unpack plugin archive.");
                }
                // Metadata-only archives have no main module yet; validation decides from metainfo/refmap.
                return validatePluginFromDirectory(unpacked.dir, unpacked.mainFile);
            } finally {
                PluginArchiveHelper.deleteRecursive(temp);
            }
        }
        if (PluginArchiveHelper.isArchive(source.getName())) {
            FileLog.e("validatePlugin: " + source + " is not a ZIP archive");
            return new PluginsController.PluginValidationResult(null, "Plugin archive is not a valid ZIP archive.");
        }
        return validatePluginFromFile(source.getAbsolutePath());
    }

    public PluginsController.PluginValidationResult validatePluginFromDirectory(File dir, File mainFile) {
        if (dir == null || !dir.isDirectory()) {
            FileLog.e("validatePluginFromDirectory: not a directory: " + dir);
            return new PluginsController.PluginValidationResult(null, "Plugin directory not found.");
        }
        if (mainFile == null || !mainFile.isFile()) {
            mainFile = PluginArchiveHelper.findMain(dir);
        }
        FileLog.d("validatePluginFromDirectory: dir=" + dir + " root="
                + PluginArchiveHelper.resolvePluginRoot(dir) + " main=" + mainFile);
        if (getPython() == null) {
            String err = lastPythonError;
            FileLog.e("validatePluginFromDirectory: Python engine unavailable (" + err + ")");
            return new PluginsController.PluginValidationResult(null, err == null
                    ? "Python engine is initializing or was not started; try again in a moment."
                    : "Python engine failed to start: " + err);
        }
        try {
            Map<String, String> metadata = readDirectoryMetadata(dir, mainFile);
            FileLog.d("validatePluginFromDirectory: metadata keys=" + metadata.keySet());
            // Structured .elyx/.eaf archives carry metainfo/refmap instead of a root main.py.
            if (metadata.isEmpty() && (mainFile == null || !mainFile.isFile())) {
                FileLog.e("validatePluginFromDirectory: no Python module or metadata in " + dir);
                return new PluginsController.PluginValidationResult(null, "Plugin archive has no Python module or metadata.");
            }
            PluginsController.PluginValidationResult result = buildValidatedPlugin(metadata, dir.getAbsolutePath());
            if (result.error != null) {
                FileLog.e("validatePluginFromDirectory: rejected " + dir + ": " + result.error);
            }
            return result;
        } catch (PyException e) {
            FileLog.e("Failed to parse metadata from " + dir + ". Error: " + e.getMessage(), e);
            return new PluginsController.PluginValidationResult(null, e.getMessage());
        } catch (Throwable t) {
            FileLog.e("Unexpected error validating plugin " + dir, t);
            return new PluginsController.PluginValidationResult(null, t.getMessage());
        }
    }

    /**
     * Metadata of a directory plugin. {@code metainfo.json} (the Elyx format) wins over the
     * docstring metadata of the main module, which is still parsed for legacy plugins.
     */
    private Map<String, String> readDirectoryMetadata(File dir, File mainFile) {
        Map<String, String> result = readDeclaredMetadata(dir);
        if (mainFile != null) {
            try {
                Map<String, String> parsed = parsePluginMetadata(mainFile.getAbsolutePath());
                for (Map.Entry<String, String> entry : parsed.entrySet()) {
                    result.putIfAbsent(entry.getKey(), entry.getValue());
                }
            } catch (Throwable t) {
                if (result.isEmpty()) {
                    throw t;
                }
                FileLog.e("Failed to parse main module metadata of " + dir, t);
            }
        }
        return result;
    }

    /** Metadata files carried by an archive (Elyx metainfo, DEX plugin.json, legacy plugin.ini). */
    private Map<String, String> readDeclaredMetadata(File dir) {
        Map<String, String> result = new java.util.LinkedHashMap<>();
        if (dir == null) {
            return result;
        }
        // Structured archives may keep metainfo/refmap inside a wrapper directory.
        java.util.List<File> searchDirs = new java.util.ArrayList<>();
        searchDirs.add(dir);
        File root = PluginArchiveHelper.resolvePluginRoot(dir);
        if (!root.equals(dir)) {
            searchDirs.add(root);
        }
        for (String name : new String[]{"metainfo.json", "metadata.json", "meta.json", "plugin.json", "manifest.json"}) {
            File metainfo = findInDirs(searchDirs, name);
            if (metainfo == null) {
                continue;
            }
            try {
                org.json.JSONObject json = new org.json.JSONObject(
                        new String(java.nio.file.Files.readAllBytes(metainfo.toPath()), StandardCharsets.UTF_8));
                java.util.Iterator<String> keys = json.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    Object value = json.opt(key);
                    if (value == null || value == org.json.JSONObject.NULL) {
                        continue;
                    }
                    String normalizedKey = metadataKey(key);
                    if (value instanceof org.json.JSONObject && METADATA_WRAPPER_KEYS.contains(normalizedKey)) {
                        // metainfo may nest the fields under a metadata/plugin section.
                        flattenMetadataObject(result, (org.json.JSONObject) value, 2);
                        continue;
                    }
                    result.put(normalizedKey, metadataValue(key, value));
                }
                FileLog.d("readDeclaredMetadata: parsed " + metainfo + " (" + result.size() + " keys)");
            } catch (Throwable t) {
                FileLog.e("Failed to parse " + metainfo, t);
            }
            if (!result.isEmpty()) {
                break;
            }
        }
        if (result.isEmpty()) {
            // Structured Elyx archives declare metadata in YAML.
            for (String name : new String[]{"metainfo.yaml", "metainfo.yml", "metadata.yaml", "metadata.yml"}) {
                File metainfo = findInDirs(searchDirs, name);
                if (metainfo == null) {
                    continue;
                }
                try {
                    parseSimpleYaml(metainfo, result);
                    FileLog.d("readDeclaredMetadata: parsed " + metainfo + " (" + result.size() + " keys)");
                } catch (Throwable t) {
                    FileLog.e("Failed to parse " + metainfo, t);
                }
                if (!result.isEmpty()) {
                    break;
                }
            }
        }
        File ini = findInDirs(searchDirs, "plugin.ini");
        if (result.isEmpty() && ini != null && ini.isFile()) {
            try {
                for (String line : java.nio.file.Files.readAllLines(ini.toPath(), StandardCharsets.UTF_8)) {
                    int eq = line.indexOf('=');
                    if (eq > 0) {
                        result.put(metadataKey(line.substring(0, eq).trim()), line.substring(eq + 1).trim());
                    }
                }
            } catch (Throwable t) {
                FileLog.e("Failed to parse " + ini, t);
            }
        }
        if (!result.containsKey("requirements")) {
            File requirements = findInDirs(searchDirs, "requirements.txt");
            if (requirements != null && requirements.isFile()) {
                try {
                    StringBuilder joined = new StringBuilder();
                    for (String line : java.nio.file.Files.readAllLines(requirements.toPath(), StandardCharsets.UTF_8)) {
                        String value = line.trim();
                        if (value.isEmpty() || value.startsWith("#")) {
                            continue;
                        }
                        if (joined.length() > 0) {
                            joined.append(',');
                        }
                        joined.append(value);
                    }
                    if (joined.length() > 0) {
                        result.put("requirements", joined.toString());
                    }
                } catch (Throwable t) {
                    FileLog.e("Failed to parse " + requirements, t);
                }
            }
        }
        return result;
    }

    private static File findInDirs(java.util.List<File> dirs, String name) {
        for (File dir : dirs) {
            File file = new File(dir, name);
            if (file.isFile()) {
                return file;
            }
        }
        return null;
    }

    /**
     * Minimal YAML reader for Elyx metainfo: leaf mappings, nested sections and scalar lists.
     * Block scalars ({@code |}, {@code >}) are skipped; required fields are plain scalars.
     */
    private static void parseSimpleYaml(File file, Map<String, String> out) throws IOException {
        String listKey = null;
        String listSeparator = ",";
        for (String line : java.nio.file.Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            if (trimmed.startsWith("-")) {
                if (listKey == null) {
                    continue;
                }
                String item = unquoteYaml(trimmed.substring(1).trim());
                if (item.isEmpty()) {
                    continue;
                }
                String existing = out.get(listKey);
                out.put(listKey, existing == null || existing.isEmpty() ? item : existing + listSeparator + item);
                continue;
            }
            int colon = trimmed.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = trimmed.substring(0, colon).trim();
            String value = trimmed.substring(colon + 1).trim();
            int comment = yamlCommentIndex(value);
            if (comment >= 0) {
                value = value.substring(0, comment).trim();
            }
            if (value.isEmpty()) {
                // A section header or the start of a list.
                listKey = key;
                listSeparator = "requirements".equals(metadataKey(key)) ? "\n" : ",";
                continue;
            }
            if (value.startsWith("|") || value.startsWith(">")) {
                listKey = null;
                continue;
            }
            if (value.startsWith("[") && value.endsWith("]")) {
                value = value.substring(1, value.length() - 1).trim();
            }
            listKey = null;
            out.put(metadataKey(key), unquoteYaml(value));
        }
    }

    private static int yamlCommentIndex(String value) {
        boolean single = false;
        boolean quoted = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\'' && !quoted) {
                single = !single;
            } else if (c == '"' && !single) {
                quoted = !quoted;
            } else if (c == '#' && !single && !quoted && (i == 0 || Character.isWhitespace(value.charAt(i - 1)))) {
                return i;
            }
        }
        return -1;
    }

    private static String unquoteYaml(String value) {
        if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"")
                || value.startsWith("'") && value.endsWith("'"))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static final java.util.Set<String> METADATA_WRAPPER_KEYS =
            new java.util.HashSet<>(java.util.Arrays.asList("metadata", "meta", "plugin", "info"));

    private static void flattenMetadataObject(Map<String, String> out, org.json.JSONObject json, int depth) {
        java.util.Iterator<String> keys = json.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = json.opt(key);
            if (value == null || value == org.json.JSONObject.NULL) {
                continue;
            }
            if (value instanceof org.json.JSONObject && depth > 0) {
                flattenMetadataObject(out, (org.json.JSONObject) value, depth - 1);
                continue;
            }
            out.putIfAbsent(metadataKey(key), metadataValue(key, value));
        }
    }

    private static String metadataKey(String key) {
        if (key == null) {
            return "";
        }
        String normalized = key.trim().toLowerCase(java.util.Locale.ROOT);
        if (normalized.length() > 4 && normalized.startsWith("__") && normalized.endsWith("__")) {
            // metainfo files sometimes reuse the module-level __id__/__name__ spelling.
            normalized = normalized.substring(2, normalized.length() - 2);
        }
        if ("appversion".equals(normalized)) {
            return "app_version";
        }
        if ("minversion".equals(normalized)) {
            return "min_version";
        }
        if ("sdkversion".equals(normalized)) {
            return "sdk_version";
        }
        if ("plugin_id".equals(normalized) || "pluginid".equals(normalized)) {
            return "id";
        }
        if ("plugin_name".equals(normalized) || "pluginname".equals(normalized)) {
            return "name";
        }
        return normalized;
    }

    private static String metadataValue(String key, Object value) {
        if (value instanceof org.json.JSONArray) {
            org.json.JSONArray array = (org.json.JSONArray) value;
            // Requirements may contain commas (version ranges), so array items are
            // separated by newlines and split accordingly.
            String separator = "requirements".equals(metadataKey(key)) ? "\n" : ",";
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < array.length(); i++) {
                if (builder.length() > 0) {
                    builder.append(separator);
                }
                builder.append(array.optString(i));
            }
            return builder.toString();
        }
        return String.valueOf(value);
    }

    public PluginsController.PluginValidationResult validatePluginFromFile(String filePath) {
        File file = new File(filePath);
        if (!file.isFile()) {
            return new PluginsController.PluginValidationResult(null, "Plugin file not found.");
        }
        if (file.length() > MAX_PLUGIN_FILE_BYTES) {
            return new PluginsController.PluginValidationResult(null, PluginStrings.get(R.string.HihigramPluginAnalysisTooLarge));
        }
        if (getPython() == null) {
            String err = lastPythonError;
            return new PluginsController.PluginValidationResult(null, err == null
                    ? "Python engine is initializing or was not started; try again in a moment."
                    : "Python engine failed to start: " + err);
        }
        try {
            return buildValidatedPlugin(parsePluginMetadata(filePath), filePath);
        } catch (PyException e) {
            FileLog.e("Failed to parse metadata from " + filePath + ". Error: " + e.getMessage(), e);
            return new PluginsController.PluginValidationResult(null, e.getMessage());
        } catch (Throwable t) {
            FileLog.e("Unexpected error validating plugin " + filePath, t);
            return new PluginsController.PluginValidationResult(null, t.getMessage());
        }
    }

    private PluginsController.PluginValidationResult buildValidatedPlugin(Map<String, String> pluginMetadata, String source) {
        String pluginId = pluginMetadata.get("id");
        String pluginName = pluginMetadata.get("name");
        if (TextUtils.isEmpty(pluginId) || TextUtils.isEmpty(pluginName)) {
            return new PluginsController.PluginValidationResult(null, "Plugin metadata must contain non-empty '__id__' and '__name__'.");
        }
        if (!pluginId.matches("^[a-zA-Z][a-zA-Z0-9_-]{1,31}$")) {
            return new PluginsController.PluginValidationResult(null, "Plugin '__id__' must be 2-32 characters long, start with a letter, and contain only latin letters, numbers, dashes and underscores.");
        }
        String appVersion = pluginMetadata.get("app_version");
        String minVersion = pluginMetadata.get("min_version");
        if (!TextUtils.isEmpty(appVersion) && !matchesVersionRequirement(BuildVars.BUILD_VERSION_STRING, appVersion)) {
            return new PluginsController.PluginValidationResult(null, "Plugin requires app version " + appVersion + ". Current is " + BuildVars.BUILD_VERSION_STRING);
        }
        if (minVersion != null) {
            String minimum = parseMinimumVersion(minVersion);
            if (minimum == null) {
                return new PluginsController.PluginValidationResult(null, LocaleController.getString(R.string.InvalidFormatError) + ": __min_version__");
            }
            if (!SharedConfig.versionBiggerOrEqual(BuildConfig.OFFICIAL_VERSION, minimum)) {
                return new PluginsController.PluginValidationResult(null, "Plugin requires app version " + minimum + " or higher. Current is " + BuildVars.BUILD_VERSION_STRING);
            }
        }
        String sdkVersion = pluginMetadata.get("sdk_version");
        if (!TextUtils.isEmpty(sdkVersion) && !matchesVersionRequirement(SDK_VERSION, sdkVersion)) {
            return new PluginsController.PluginValidationResult(null, "Plugin requires SDK version " + sdkVersion + ". Current is " + SDK_VERSION);
        }
        Plugin plugin = new Plugin(pluginId, pluginName);
        plugin.setEngine(PluginsConstants.PYTHON);
        plugin.setAuthor(pluginMetadata.getOrDefault("author", LocaleController.getString(R.string.PluginNoAuthor)));
        plugin.setDescription(pluginMetadata.getOrDefault("description", LocaleController.getString(R.string.PluginNoDescription)));
        plugin.setIcon(pluginMetadata.get("icon"));
        plugin.setVersion(pluginMetadata.getOrDefault("version", "1.0"));
        plugin.setAppVersion(appVersion);
        plugin.setSdkVersion(!TextUtils.isEmpty(sdkVersion) ? sdkVersion : "v" + SDK_VERSION);
        plugin.setRequirements(splitRequirements(pluginMetadata.get("requirements")));
        plugin.setMinVersion(minVersion);
        List<String> permissions = splitRequirements(pluginMetadata.get("permissions"));
        plugin.permissions = app.exteraless.plugins.PluginPermissions.sanitize(permissions);
        plugin.permissionsDeclared = pluginMetadata.containsKey("permissions");
        String requiresRaw = pluginMetadata.get("requires");
        if (!TextUtils.isEmpty(requiresRaw)) {
            try {
                org.json.JSONObject json = new org.json.JSONObject(requiresRaw);
                Map<String, String[]> requires = new java.util.LinkedHashMap<>();
                java.util.Iterator<String> keys = json.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    Object value = json.opt(key);
                    String version = null;
                    String url = null;
                    if (value instanceof org.json.JSONObject) {
                        org.json.JSONObject dependency = (org.json.JSONObject) value;
                        version = dependency.optString("min_version", dependency.optString("version", null));
                        url = dependency.optString("url", null);
                    } else if (value instanceof org.json.JSONArray) {
                        org.json.JSONArray array = (org.json.JSONArray) value;
                        version = array.length() > 0 ? array.optString(0, null) : null;
                        url = array.length() > 1 ? array.optString(1, null) : null;
                    } else if (value != null && value != org.json.JSONObject.NULL) {
                        version = String.valueOf(value);
                    }
                    requires.put(key, new String[]{version, url});
                }
                plugin.setRequires(requires);
            } catch (Throwable t) {
                FileLog.e("Failed to parse plugin requires of " + pluginId, t);
            }
        }
        plugin.setEnabled(getPluginsController().preferences.getBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId, false));
        FileLog.d("Validated plugin " + pluginId + " from " + source + " (permissions=" + plugin.permissions + ")");
        return new PluginsController.PluginValidationResult(plugin, null);
    }

    @Override
    public List<SettingItem> loadPluginSettings(String pluginId) {
        try {
            Plugin plugin = getPluginsController().plugins.get(pluginId);
            PyObject instance = pluginInstances.get(pluginId);
            if (plugin != null && plugin.isEnabled() && !plugin.hasError() && instance != null) {
                PyObject items = instance.callAttr(PluginsConstants.CREATE_SETTINGS);
                if (items == null) {
                    return null;
                }
                List<PyObject> definitions = items.asList();
                if (definitions.isEmpty()) {
                    return null;
                }
                return parsePySettingDefinitions(definitions);
            }
            getPluginsController().invalidatePluginSettings(pluginId);
            return null;
        } catch (Exception e) {
            FileLog.e("Failed to load plugin settings", e);
            return null;
        }
    }

    public List<SettingItem> parsePySettingDefinitions(List<PyObject> definitions) {
        ArrayList<SettingItem> items = new ArrayList<>(definitions.size());
        for (PyObject item : definitions) {
            if (item == null) {
                continue;
            }
            SettingItem parsed = null;
            String type = PyObjectUtils.getString(item, PluginsConstants.Settings.TYPE, null);
            if (type == null) {
                FileLog.w("A setting item in a plugin is missing its 'type'. Skipping.");
                continue;
            }

            String key = PyObjectUtils.getString(item, PluginsConstants.Settings.KEY, null);
            String text = PyObjectUtils.getString(item, PluginsConstants.Settings.TEXT, null);
            String subtext = PyObjectUtils.getString(item, PluginsConstants.Settings.SUBTEXT, null);
            String icon = PyObjectUtils.getString(item, PluginsConstants.Settings.ICON, null);
            PyObject onChange = item.get(PluginsConstants.Settings.ON_CHANGE);
            PyObject onLongClick = item.get(PluginsConstants.Settings.ON_LONG_CLICK);
            String linkAlias = PyObjectUtils.getString(item, PluginsConstants.Settings.LINK_ALIAS, null);
            PyObject defaultValue = item.get(PluginsConstants.Settings.DEFAULT);
            PyObject onClick = item.get(PluginsConstants.Settings.ON_CLICK);
            PyObject createSubFragment = item.get(PluginsConstants.Settings.CREATE_SUB_FRAGMENT);

            switch (type) {
                case PluginsConstants.Settings.TYPE_EDIT_TEXT -> {
                    String hint = PyObjectUtils.getString(item, PluginsConstants.Settings.HINT, null);
                    boolean multiline = PyObjectUtils.getBoolean(item, PluginsConstants.Settings.MULTILINE, false);
                    int maxLength = PyObjectUtils.getInt(item, PluginsConstants.Settings.MAX_LENGTH, 256);
                    String mask = PyObjectUtils.getString(item, PluginsConstants.Settings.MASK, null);
                    if (key != null && hint != null) {
                        parsed = new EditTextSetting(key, hint, defaultValue != null ? defaultValue.toString() : "", multiline, maxLength, mask, onChange);
                    }
                }
                case PluginsConstants.Settings.TYPE_HEADER -> {
                    if (text != null) {
                        parsed = new HeaderSetting(text);
                    }
                }
                case PluginsConstants.Settings.TYPE_SWITCH -> {
                    if (key != null && text != null && defaultValue != null) {
                        parsed = new SwitchSetting(key, text, defaultValue.toBoolean(), subtext, icon, onChange, onLongClick, linkAlias);
                    }
                }
                case PluginsConstants.Settings.TYPE_TEXT -> {
                    boolean accent = PyObjectUtils.getBoolean(item, PluginsConstants.Settings.ACCENT, false);
                    boolean red = PyObjectUtils.getBoolean(item, PluginsConstants.Settings.RED, false);
                    if (text != null) {
                        parsed = new TextSetting(text, subtext, icon, accent, red, onClick, createSubFragment, onLongClick, linkAlias);
                    }
                }
                case PluginsConstants.Settings.TYPE_CUSTOM -> {
                    PyObject factory = item.get(PluginsConstants.Settings.FACTORY);
                    PyObject factoryArgs = item.get(PluginsConstants.Settings.FACTORY_ARGS);
                    PyObject uItem = item.get(PluginsConstants.Settings.ITEM);
                    PyObject view = item.get(PluginsConstants.Settings.VIEW);
                    if (factory != null) {
                        CustomSetting.Factory<?> nativeFactory = PyObjectUtils.toJavaCompat(factory, CustomSetting.Factory.class);
                        if (nativeFactory != null) {
                            parsed = factoryArgs != null
                                    ? new CustomSetting(nativeFactory, factoryArgs, onClick, createSubFragment, onLongClick, linkAlias)
                                    : new CustomSetting(nativeFactory, onClick, createSubFragment, onLongClick, linkAlias);
                        }
                    } else if (uItem != null) {
                        UItem nativeItem = PyObjectUtils.toJavaCompat(uItem, UItem.class);
                        if (nativeItem != null) {
                            parsed = new CustomSetting(nativeItem, onClick, createSubFragment, onLongClick, linkAlias);
                        }
                    } else if (view != null) {
                        View nativeView = PyObjectUtils.toJavaCompat(view, View.class);
                        if (nativeView != null) {
                            parsed = new CustomSetting(nativeView, onClick, createSubFragment, onLongClick, linkAlias);
                        }
                    }
                }
                case PluginsConstants.Settings.TYPE_INPUT -> {
                    if (key != null && text != null) {
                        parsed = new InputSetting(key, text, defaultValue != null ? defaultValue.toString() : "", subtext, icon, onChange, onLongClick, linkAlias);
                    }
                }
                case PluginsConstants.Settings.TYPE_SELECTOR -> {
                    String[] selectorItems = PyObjectUtils.getStringArray(item, PluginsConstants.Settings.ITEMS, null);
                    if (key != null && text != null && selectorItems != null && selectorItems.length != 0 && defaultValue != null) {
                        parsed = new SelectorSetting(key, text, defaultValue.toInt(), selectorItems, icon, onChange, onLongClick, linkAlias);
                    }
                }
                case PluginsConstants.Settings.TYPE_DIVIDER -> parsed = new DividerSetting(text);
            }

            if (parsed != null) {
                items.add(parsed);
            }
        }
        return items;
    }

    private static void closeQuietly(PyObject pyObject) {
        if (pyObject != null) {
            try {
                pyObject.close();
            } catch (PyException ignored) {
            }
        }
    }

    private <T> PluginsController.HookResult<T> executeHook(String pluginId, T value, Class<T> cls, String payloadKey, PyMethodCaller<T> caller, Utilities.Callback<PyException> callback) {
        return executeHook(pluginInstances.get(pluginId), value, cls, payloadKey, caller, callback);
    }

    public <T> PluginsController.HookResult<T> executeHook(PyObject plugin, T value, Class<T> cls, String payloadKey, PyMethodCaller<T> caller, Utilities.Callback<PyException> callback) {
        if (plugin == null || !PyObjectUtils.getBoolean(plugin, "enabled", false) || PyObjectUtils.getString(plugin, "error_message", null) != null) {
            return new PluginsController.HookResult<>(value, false, false);
        }
        try {
            PyObject result = caller.call(plugin, value);
            if (result != null) {
                try {
                    String strategy = PyObjectUtils.getString(result, PluginsConstants.STRATEGY, PluginsConstants.Strategy.DEFAULT, true);
                    if (PluginsConstants.Strategy.CANCEL.equals(strategy)) {
                        return new PluginsController.HookResult<>(null, true, false);
                    }
                    if (strategy.endsWith(PluginsConstants.Strategy.MODIFY) || strategy.endsWith(PluginsConstants.Strategy.MODIFY_FINAL)) {
                        T current = value;
                        PyObject payload = result.callAttr("get", payloadKey);
                        if (payload != null) {
                            try {
                                current = payload.toJava(cls);
                            } finally {
                                closeQuietly(payload);
                            }
                        }
                        return new PluginsController.HookResult<>(current, false, strategy.endsWith(PluginsConstants.Strategy.MODIFY_FINAL));
                    }
                } finally {
                    closeQuietly(result);
                }
            }
        } catch (PyException e) {
            if (callback != null) {
                callback.run(e);
            }
        }
        return new PluginsController.HookResult<>(value, false, false);
    }

    @Override
    public void executeOnAppEvent(String eventName) {
        if (!sdkInitialized || ExteraConfig.pluginsSafeMode) {
            return;
        }
        Python python = getPython();
        if (python == null) {
            return;
        }
        PyObject module = python.getModule("base_plugin");
        if (module == null) {
            return;
        }
        PyObject appEventClass = module.get("AppEvent");
        if (appEventClass == null) {
            return;
        }
        PyObject appEvent = appEventClass.call(eventName);
        try {
            if (debuggerListener != null) {
                try {
                    debuggerListener.callAttr(PluginsConstants.ON_APP_EVENT, appEvent);
                } catch (PyException e) {
                    FileLog.e("Failed to execute app event for debugger listener", e);
                }
            }
            for (PyObject plugin : pluginInstances.values()) {
                if (PyObjectUtils.getBoolean(plugin, "enabled", false) && PyObjectUtils.getString(plugin, "error_message", null) == null) {
                    try {
                        plugin.callAttr(PluginsConstants.ON_APP_EVENT, appEvent);
                    } catch (PyException e) {
                        FileLog.e("Failed to execute app " + eventName + " for " + PyObjectUtils.getString(plugin, "id", null), e);
                    }
                }
            }
        } finally {
            if (appEvent != null) {
                appEvent.close();
            }
        }
    }

    /** Static capability scan of a plugin source/archive, as JSON (see extera_utils.capability_scan). */
    public String scanCapabilitiesJson(String path) {
        if (TextUtils.isEmpty(path) || getPython() == null) {
            return null;
        }
        try {
            PyObject result = getPython().getModule("extera_utils.capability_scan")
                    .callAttr("scan_json", path);
            return result != null ? result.toString() : null;
        } catch (Throwable t) {
            FileLog.e("Failed to scan capabilities of " + path, t);
            return null;
        }
    }

    public boolean dispatchIntentHook(Intent intent, boolean before) {
        if (!sdkInitialized || ExteraConfig.pluginsSafeMode || intent == null) {
            return false;
        }
        Python py = getPython();
        if (py == null) {
            return false;
        }
        try {
            PyObject module = py.getModule("intents");
            if (module == null) {
                return false;
            }
            PyObject manager = module.callAttr("get_intents_manager");
            if (manager == null) {
                return false;
            }
            PyObject result = manager.callAttr("dispatch_intent", intent, before ? "before" : "after");
            return result != null && result.toBoolean();
        } catch (Throwable t) {
            FileLog.e("Failed to dispatch intent hook", t);
            return false;
        }
    }

    /** Returns true when a plugin consumed the file-open event. */
    public boolean onFileOpen(int place, File file, String fileName, MessageObject message, Activity activity, BaseFragment parentFragment) {
        if (!sdkInitialized || ExteraConfig.pluginsSafeMode) {
            return false;
        }
        Python py = getPython();
        if (py == null) {
            return false;
        }
        try {
            PyObject module = py.getModule("file_utils");
            if (module == null) {
                return false;
            }
            PyObject filesController = module.get("FilesController");
            if (filesController == null) {
                return false;
            }
            PyObject result = filesController.callAttr("dispatch", place, file, fileName, message, activity, parentFragment);
            return result != null && result.toBoolean();
        } catch (Throwable t) {
            FileLog.e("Failed to dispatch file open", t);
            return false;
        }
    }

    @Override
    public PluginsController.HookResult<TLObject> executePreRequestHook(String hookName, int account, TLObject request, String pluginId) {
        return executeHook(pluginId, request, TLObject.class, PluginsConstants.REQUEST,
                (plugin, value) -> callAccountHook(account, plugin, "pre_request_hook", hookName, account, value),
                error -> FileLog.e("Failed to execute pre_request_hook in " + pluginId + " for " + hookName, error));
    }

    private PyObject callAccountHook(int account, PyObject plugin, String method, Object... args) {
        app.exteraless.plugins.PythonThreadState.onCall();
        PyObject dispatcher = accountHookDispatcher;
        if (dispatcher == null) {
            return plugin.callAttr(method, args);
        }
        // Keep the scope and callback in a single Python invocation on Java-owned threads.
        Object[] dispatchArgs = new Object[3 + args.length];
        dispatchArgs[0] = account;
        dispatchArgs[1] = plugin;
        dispatchArgs[2] = method;
        System.arraycopy(args, 0, dispatchArgs, 3, args.length);
        return dispatcher.call(dispatchArgs);
    }

    public PluginsController.HookResult<PluginsHooks.PostRequestResult> executePostRequestHook(String hookName, int account, TLObject response, TLRPC.TL_error error, PyObject plugin) {
        if (plugin != null) {
            try {
                PyObject result = callAccountHook(account, plugin, "post_request_hook", hookName, account, response, error);
                if (result != null) {
                    String strategy = PyObjectUtils.getString(result, PluginsConstants.STRATEGY, "", true);
                    if (strategy.endsWith(PluginsConstants.Strategy.MODIFY) || strategy.endsWith(PluginsConstants.Strategy.MODIFY_FINAL)) {
                        PyObject responseObject = result.callAttr("get", PluginsConstants.RESPONSE);
                        if (responseObject != null) {
                            response = responseObject.toJava(TLObject.class);
                        }
                        PyObject errorObject = result.callAttr("get", PluginsConstants.ERROR);
                        if (errorObject != null) {
                            error = errorObject.toJava(TLRPC.TL_error.class);
                        }
                        if (strategy.endsWith(PluginsConstants.Strategy.MODIFY_FINAL)) {
                            return new PluginsController.HookResult<>(new PluginsHooks.PostRequestResult(response, error), false, true);
                        }
                    } else if (PluginsConstants.Strategy.CANCEL.equals(strategy)) {
                        return new PluginsController.HookResult<>(new PluginsHooks.PostRequestResult(response, error), true, false);
                    }
                }
            } catch (PyException e) {
                FileLog.e("Failed to execute post_request_hook for " + hookName, e);
            }
        }
        return new PluginsController.HookResult<>(new PluginsHooks.PostRequestResult(response, error), false, false);
    }

    @Override
    public PluginsController.HookResult<PluginsHooks.PostRequestResult> executePostRequestHook(String hookName, int account, TLObject response, TLRPC.TL_error error, String pluginId) {
        return executePostRequestHook(hookName, account, response, error, pluginInstances.get(pluginId));
    }

    @Override
    public PluginsController.HookResult<TLRPC.Update> executeUpdateHook(String hookName, int account, TLRPC.Update update, String pluginId) {
        return executeHook(pluginId, update, TLRPC.Update.class, PluginsConstants.UPDATE,
                (plugin, value) -> callAccountHook(account, plugin, "on_update_hook", hookName, account, value),
                error -> FileLog.e("Failed to execute on_update_hook for " + hookName, error));
    }

    @Override
    public PluginsController.HookResult<TLRPC.Updates> executeUpdatesHook(String hookName, int account, TLRPC.Updates updates, String pluginId) {
        return executeHook(pluginId, updates, TLRPC.Updates.class, PluginsConstants.UPDATES,
                (plugin, value) -> callAccountHook(account, plugin, "on_updates_hook", hookName, account, value),
                error -> FileLog.e("Failed to execute on_updates_hook for " + hookName, error));
    }

    @Override
    public PluginsController.HookResult<SendMessagesHelper.SendMessageParams> executeSendMessageHook(int account, SendMessagesHelper.SendMessageParams params, String pluginId) {
        return executeHook(pluginId, params, SendMessagesHelper.SendMessageParams.class, PluginsConstants.PARAMS,
                (plugin, value) -> callAccountHook(account, plugin, "on_send_message_hook", account, value),
                error -> FileLog.e("Failed to execute on_send_message_hook for " + pluginId, error));
    }

    public String fetchParameterValue(String filePath, String key) {
        if (filePath == null) {
            return null;
        }
        try {
            File file = new File(filePath);
            if (file.exists() && file.isFile()) {
                return parsePluginMetadata(filePath).get(key);
            }
            FileLog.d("fetchParameterValue: not a file: " + filePath);
        } catch (Throwable t) {
            FileLog.e("fetchParameterValue: cannot read metadata of " + filePath, t);
        }
        return null;
    }

    public Map<String, String> parsePluginMetadata(String filePath) {
        HashMap<String, String> result = new HashMap<>();
        if (filePath == null) {
            return result;
        }
        File file = new File(filePath);
        if (!file.isFile()) {
            return result;
        }
        if (file.length() > MAX_PLUGIN_FILE_BYTES) {
            throw new IllegalArgumentException(PluginStrings.get(R.string.HihigramPluginAnalysisTooLarge));
        }
        if (getPython() == null) {
            FileLog.e("Python engine not initialized, cannot parse metadata for " + filePath);
            return result;
        }
        if (PluginArchiveHelper.isZip(file)) {
            File temp = new File(ApplicationLoader.applicationContext.getCacheDir(),
                    "meta_" + System.currentTimeMillis());
            try {
                PluginArchiveHelper.Unpacked unpacked = PluginArchiveHelper.unpackArchive(file, temp);
                if (unpacked == null) {
                    throw new IllegalArgumentException("Cannot unpack plugin archive");
                }
                result.putAll(readDeclaredMetadata(unpacked.dir));
                if (unpacked.mainFile != null) {
                    Map<String, String> fromMain = parsePluginMetadata(unpacked.mainFile.getAbsolutePath());
                    for (Map.Entry<String, String> entry : fromMain.entrySet()) {
                        result.putIfAbsent(entry.getKey(), entry.getValue());
                    }
                }
                return result;
            } finally {
                PluginArchiveHelper.deleteRecursive(temp);
            }
        }
        try {
            PyObject metadata = getPython().getModule("extera_utils.metadata_parser").callAttr("get_metadata", filePath);
            if (metadata != null) {
                for (Map.Entry<PyObject, PyObject> entry : metadata.asMap().entrySet()) {
                    PyObject value = entry.getValue();
                    // Python None represents an absent metadata value.
                    if (value != null) {
                        result.put(entry.getKey().toString(), value.toString());
                    }
                }
            }
        } catch (PyException e) {
            FileLog.e("Failed to parse metadata from " + filePath + ". Error: " + e.getMessage(), e);
            throw e;
        }
        return result;
    }

    private List<String> splitRequirements(String requirementsValue) {
        ArrayList<String> requirements = new ArrayList<>();
        if (TextUtils.isEmpty(requirementsValue)) {
            return requirements;
        }
        for (String part : requirementsValue.contains("\n")
                ? requirementsValue.split("\n") : requirementsValue.split(",")) {
            String value = part != null ? part.trim() : null;
            if (!TextUtils.isEmpty(value)) {
                requirements.add(value);
            }
        }
        return requirements;
    }

    private static String parseMinimumVersion(String requirement) {
        java.util.regex.Matcher matcher = VERSION_REQUIREMENT_PATTERN.matcher(requirement);
        if (!matcher.matches() || (matcher.group(1) != null && !">=".equals(matcher.group(1)))) {
            return null;
        }
        String version = matcher.group(2);
        try {
            for (String part : version.split("\\.")) {
                Integer.parseInt(part);
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return version;
    }

    public static boolean matchesVersionRequirement(String currentVersion, String requirement) {
        if (TextUtils.isEmpty(currentVersion) || TextUtils.isEmpty(requirement)) {
            return true;
        }
        for (String part : requirement.split(",")) {
            String piece = part != null ? part.trim() : null;
            if (TextUtils.isEmpty(piece)) {
                continue;
            }
            java.util.regex.Matcher matcher = VERSION_REQUIREMENT_PATTERN.matcher(piece);
            if (!matcher.matches()) {
                continue;
            }
            String operator = matcher.group(1);
            String requiredVersion = matcher.group(2);
            int compare = compareVersions(currentVersion, requiredVersion);
            if (TextUtils.isEmpty(operator) || "==".equals(operator)) {
                if (compare != 0) {
                    return false;
                }
            } else if (">".equals(operator)) {
                if (compare <= 0) {
                    return false;
                }
            } else if (">=".equals(operator)) {
                if (compare < 0) {
                    return false;
                }
            } else if ("<".equals(operator)) {
                if (compare >= 0) {
                    return false;
                }
            } else if ("<=".equals(operator)) {
                if (compare > 0) {
                    return false;
                }
            } else if ("!=".equals(operator) && compare == 0) {
                return false;
            }
        }
        return true;
    }

    public static int compareVersions(String left, String right) {
        String[] leftParts = left.replaceFirst("^v", "").split("\\.");
        String[] rightParts = right.replaceFirst("^v", "").split("\\.");
        int length = Math.max(leftParts.length, rightParts.length);
        for (int i = 0; i < length; i++) {
            String leftPart = i < leftParts.length ? leftParts[i] : "";
            String rightPart = i < rightParts.length ? rightParts[i] : "";
            int comparison = compareVersionPart(leftPart, rightPart);
            if (comparison != 0) {
                return comparison;
            }
        }
        return 0;
    }

    private static int compareVersionPart(String left, String right) {
        String leftDigits = leadingDigits(left);
        String rightDigits = leadingDigits(right);
        if (!leftDigits.equals(rightDigits)) {
            if (leftDigits.isEmpty()) {
                return rightDigits.isEmpty() ? 0 : -1;
            }
            if (rightDigits.isEmpty()) {
                return 1;
            }
            try {
                return Integer.compare(Integer.parseInt(leftDigits), Integer.parseInt(rightDigits));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        if (!left.equals(right)) {
            return left.endsWith("beta") ? -1 : 1;
        }
        return 0;
    }

    private static String leadingDigits(String part) {
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < part.length(); i++) {
            char ch = part.charAt(i);
            if (Character.isDigit(ch)) {
                digits.append(ch);
            } else {
                break;
            }
        }
        return digits.toString();
    }

    private void cachePluginSetting(String pluginId, String key, Object value) {
        if (value == null) {
            ConcurrentHashMap<String, Object> cached = settingsCache.get(pluginId);
            if (cached != null) {
                cached.remove(key);
            }
        } else {
            settingsCache.computeIfAbsent(pluginId, ignored -> new ConcurrentHashMap<>()).put(key, value);
        }
    }

    @Override
    public Object getPluginSetting(String pluginId, String key, Object defaultValue) {
        ConcurrentHashMap<String, Object> cached = settingsCache.get(pluginId);
        if (cached != null && cached.containsKey(key)) {
            return cached.get(key);
        }
        if (getPython() == null) {
            return defaultValue;
        }
        try {
            PyObject value = getPython().getModule("plugin_settings").callAttr("get_setting", pluginId, key, defaultValue);
            if (value != null) {
                Object javaValue;
                if (defaultValue instanceof Boolean) {
                    javaValue = value.toBoolean();
                } else if (defaultValue instanceof Integer) {
                    javaValue = value.toInt();
                } else if (defaultValue instanceof String) {
                    javaValue = value.toString();
                } else if (defaultValue instanceof Float) {
                    javaValue = value.toFloat();
                } else if (defaultValue instanceof Long) {
                    javaValue = value.toLong();
                } else if (defaultValue == null) {
                    javaValue = value.toJava(Object.class);
                } else {
                    javaValue = value.toJava(defaultValue.getClass());
                }
                cachePluginSetting(pluginId, key, javaValue);
                return javaValue;
            }
        } catch (PyException e) {
            FileLog.e("Failed to get plugin setting " + pluginId + "/" + key, e);
        }
        return defaultValue;
    }

    @Override
    public void setPluginSetting(String pluginId, String key, Object value) {
        cachePluginSetting(pluginId, key, value);
        if (getPython() == null) {
            return;
        }
        try {
            getPython().getModule("plugin_settings").callAttr("set_setting", pluginId, key, value);
        } catch (PyException e) {
            FileLog.e("Failed to set plugin setting " + pluginId + "/" + key, e);
        }
    }

    @Override
    public void clearPluginSettings(String pluginId) {
        settingsCache.remove(pluginId);
        if (getPython() == null) {
            return;
        }
        try {
            getPython().getModule("plugin_settings").callAttr("clear_settings", pluginId);
        } catch (PyException e) {
            FileLog.e("Failed to clear plugin settings for " + pluginId, e);
        }
    }

    @Override
    public Map<String, ?> getAllPluginSettings(String pluginId) {
        if (getPython() == null) {
            return null;
        }
        try {
            PyObject value = getPython().getModule("plugin_settings").callAttr("get_all_settings", pluginId);
            if (value != null) {
                HashMap<String, Object> map = new HashMap<>();
                for (Map.Entry<PyObject, PyObject> entry : value.asMap().entrySet()) {
                    if (entry.getKey() != null) {
                        map.put(entry.getKey().toString(), entry.getValue() != null ? entry.getValue().toJava(Object.class) : null);
                    }
                }
                ConcurrentHashMap<String, Object> cached = new ConcurrentHashMap<>();
                for (Map.Entry<String, Object> entry : map.entrySet()) {
                    if (entry.getValue() != null) {
                        cached.put(entry.getKey(), entry.getValue());
                    }
                }
                settingsCache.put(pluginId, cached);
                return map;
            }
        } catch (PyException e) {
            FileLog.e("Failed to get all plugin settings for " + pluginId, e);
        }
        return null;
    }

    @Override
    public String getPluginPath(String pluginId) {
        File dir = getPluginDir(pluginId);
        if (dir != null && dir.isDirectory()) {
            return dir.getAbsolutePath();
        }
        return getPluginsController().pluginsDir.getAbsolutePath() + File.separator + pluginId + ".py";
    }

    @Override
    public void deletePlugin(String pluginId, Utilities.Callback<String> callback) {
        unloadPlugin(pluginId);
        PipController.INSTANCE.uninstallDependencies(pluginId);
        pruneDependencyPaths();
        getPluginsController().plugins.remove(pluginId);
        // Clear stored settings first: the settings writer recreates the plugin directory.
        getPluginsController().clearPluginSettingsPreferences(pluginId);
        File dir = getPluginDir(pluginId);
        if (dir != null) {
            PluginArchiveHelper.deleteRecursive(dir);
        }
        File file = new File(getPluginsController().pluginsDir, pluginId + ".py");
        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
        for (String extension : new String[]{PluginsConstants.PLUGINS_EXT_ELYX, PluginsConstants.PLUGINS_EXT_EAF, PluginsConstants.PLUGINS_EXT_DEX}) {
            File archive = new File(getPluginsController().pluginsDir, pluginId + extension);
            if (archive.exists()) {
                //noinspection ResultOfMethodCallIgnored
                archive.delete();
            }
        }
        if (PluginsController.isPluginPinned(pluginId)) {
            PluginsController.setPluginPinned(pluginId, false);
        }
        SharedPreferences legacy = ApplicationLoader.applicationContext != null
                ? ApplicationLoader.applicationContext.getSharedPreferences(
                PluginsConstants.SETTINGS_PREFS_PREFIX + pluginId, android.content.Context.MODE_PRIVATE)
                : null;
        if (legacy != null) {
            legacy.edit().clear().apply();
        }
        app.exteraless.plugins.PluginPermissions.clear(pluginId);
        app.exteraless.plugins.PluginTrustLevel.clear(pluginId);
        app.exteraless.plugins.PluginCapabilityScan.clear(pluginId);
        getPluginsController().notifyPluginsChanged();
        if (callback != null) {
            AndroidUtilities.runOnUIThread(() -> callback.run(null));
        }
    }

    @Override
    public void showInstallDialog(BaseFragment baseFragment, InstallPluginBottomSheet.PluginInstallParams pluginInstallParams) {
        if (pluginInstallParams == null) {
            FileLog.e("Python showInstallDialog: null install params");
            return;
        }
        FileLog.d("Python showInstallDialog: " + pluginInstallParams.filePath
                + " archiveDir=" + pluginInstallParams.archiveDir);
        PluginsController.runOnPluginsQueue(() -> {
            PluginsController.PluginValidationResult validationResult;
            String pluginName = null;
            try {
                File file = new File(pluginInstallParams.filePath);
                pluginName = fetchParameterValue(pluginInstallParams.filePath, "name");
                if (TextUtils.isEmpty(pluginName) && file.exists()) {
                    pluginName = file.getName();
                }
                validationResult = pluginInstallParams.archiveDir != null
                        ? validatePluginFromDirectory(new File(pluginInstallParams.archiveDir),
                                PluginArchiveHelper.findMain(new File(pluginInstallParams.archiveDir)))
                        : validatePlugin(file);
            } catch (Throwable t) {
                FileLog.e("Python showInstallDialog: validation crashed for " + pluginInstallParams.filePath, t);
                validationResult = new PluginsController.PluginValidationResult(null, t.getMessage());
            }
            if (validationResult != null && validationResult.error == null && validationResult.plugin != null) {
                FileLog.d("Python showInstallDialog: validated " + validationResult.plugin.getId());
            } else {
                FileLog.e("Python showInstallDialog: validation failed for " + pluginInstallParams.filePath
                        + ": " + (validationResult != null ? validationResult.error : null));
            }
            String finalPluginName = pluginName;
            PluginsController.PluginValidationResult finalResult = validationResult;
            AndroidUtilities.runOnUIThread(() -> {
                if (baseFragment == null || baseFragment.isFinishing() || !AndroidUtilities.isActivityRunning(baseFragment.getParentActivity())) {
                    FileLog.e("Python showInstallDialog: fragment is not running, dialog not shown");
                    return;
                }
                if (finalResult != null && finalResult.error == null && finalResult.plugin != null) {
                    new InstallPluginBottomSheet(baseFragment, finalResult, pluginInstallParams).show();
                } else {
                    final String validationError = finalResult != null && finalResult.error != null
                            ? finalResult.error : "Cannot validate plugin metadata";
                    BulletinFactory.of(baseFragment)
                            .createSimpleBulletin(
                                    R.raw.error,
                                    LocaleController.formatString(R.string.PluginInstallError, finalPluginName),
                                    LocaleController.getString(R.string.Copy),
                                    () -> {
                                        if (AndroidUtilities.addToClipboard(validationError)) {
                                            BulletinFactory.of(baseFragment).createCopyBulletin(LocaleController.getString(R.string.TextCopied)).show();
                                        }
                                    })
                            .show();
                }
            });
        });
    }

    @Override
    public void openPluginSettings(String pluginId, BaseFragment baseFragment) {
        Plugin plugin = getPluginsController().plugins.get(pluginId);
        if (plugin != null) {
            openPluginSettings(plugin, baseFragment);
        }
    }

    @Override
    public void openPluginSettings(Plugin plugin, BaseFragment baseFragment) {
        if (plugin == null) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> baseFragment.presentFragment(new PluginSettingsActivity(plugin)));
    }

    @Override
    public void openPluginSetting(Plugin plugin, String settingId, BaseFragment baseFragment) {
        if (plugin == null || baseFragment == null || baseFragment.isFinishing()) {
            return;
        }
        final int account = baseFragment.getCurrentAccount();
        final long ownerId = UserConfig.getInstance(account).getClientUserId();
        PluginsController.runOnPluginsQueue(() -> {
            if (baseFragment.isFinishing() || baseFragment.getCurrentAccount() != account
                    || UserConfig.getInstance(account).getClientUserId() != ownerId
                    || !ExteraConfig.pluginsEngine || ExteraConfig.pluginsSafeMode) {
                return;
            }
            FileLog.d("Opening plugin setting: " + plugin.getId() + "/" + settingId);
            PluginSettingsActivity activity;
            if (settingId == null || !settingId.contains(":")) {
                activity = new PluginSettingsActivity(plugin, settingId);
            } else {
                List<SettingItem> definitions = getPluginsController().settings.get(plugin.getId());
                if (definitions == null) {
                    return;
                }
                String[] path = settingId.split(":", -1);
                TextSetting matchedTextSetting = null;
                List<SettingItem> currentDefinitions = definitions;
                for (int i = 0; i < path.length - 1; i++) {
                    String link = path[i];
                    matchedTextSetting = null;
                    List<SettingItem> nextDefinitions = null;
                    for (SettingItem item : currentDefinitions) {
                        if (!TextUtils.isEmpty(link) && item instanceof TextSetting textSetting && TextUtils.equals(link, textSetting.linkAlias)) {
                            try {
                                PyObject subFragment = textSetting.createSubFragmentCallback != null ? textSetting.createSubFragmentCallback.call() : null;
                                if (subFragment != null) {
                                    nextDefinitions = parsePySettingDefinitions(subFragment.asList());
                                    matchedTextSetting = textSetting;
                                }
                            } catch (Exception ignored) {
                            }
                            break;
                        }
                    }
                    if (matchedTextSetting == null || nextDefinitions == null || TextUtils.isEmpty(path[path.length - 1])) {
                        AndroidUtilities.runOnUIThread(() -> {
                            if (!baseFragment.isFinishing() && baseFragment.getCurrentAccount() == account
                                    && UserConfig.getInstance(account).getClientUserId() == ownerId) {
                                BulletinFactory.of(baseFragment).createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.PluginSettingNotFound)).show();
                            }
                        });
                        return;
                    }
                    currentDefinitions = nextDefinitions;
                }
                activity = new PluginSettingsActivity(plugin, matchedTextSetting.text, currentDefinitions, matchedTextSetting.createSubFragmentCallback, path[path.length - 1])
                        .setSettingsLinkPrefix(String.join(":", Arrays.copyOf(path, path.length - 1)));
            }
            PluginSettingsActivity finalActivity = activity;
            AndroidUtilities.runOnUIThread(() -> {
                if (baseFragment.isFinishing() || baseFragment.getCurrentAccount() != account
                        || UserConfig.getInstance(account).getClientUserId() != ownerId
                        || LaunchActivity.getSafeLastFragment() != baseFragment
                        || !ExteraConfig.pluginsEngine || ExteraConfig.pluginsSafeMode) {
                    return;
                }
                finalActivity.setCurrentAccount(account);
                if (baseFragment.presentFragment(finalActivity)) {
                    finalActivity.checkTargetSetting();
                }
            });
        });
    }

    @Override
    public void openPluginSetting(String pluginId, String settingId, BaseFragment baseFragment) {
        Plugin plugin = getPluginsController().plugins.get(pluginId);
        if (plugin != null) {
            openPluginSetting(plugin, settingId, baseFragment);
        }
    }

    @Override
    public void sharePlugin(String pluginId) {
        BaseFragment lastFragment = LaunchActivity.getSafeLastFragment();
        if (lastFragment == null) {
            return;
        }
        String pluginPath = getPluginPath(pluginId);
        File tempDir = new File(ApplicationLoader.getFilesDirFixed(), "temp");
        if (!tempDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            tempDir.mkdirs();
        }
        File pluginDir = getPluginDir(pluginId);
        boolean directoryPlugin = pluginDir != null && pluginDir.isDirectory();
        File outputFile = new File(tempDir, pluginId + (directoryPlugin ? PluginsConstants.PLUGINS_EXT_ELYX : PluginsConstants.PLUGINS_EXT));
        try {
            if (directoryPlugin) {
                if (!PluginArchiveHelper.zipTree(pluginDir, outputFile)) {
                    throw new IOException("Cannot pack plugin directory");
                }
            } else {
                copyFile(pluginPath, outputFile);
            }
            Uri uri = FileProvider.getUriForFile(lastFragment.getContext(), ApplicationLoader.getApplicationId() + ".provider", outputFile);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.setType("application/x-plugin");
            lastFragment.startActivityForResult(Intent.createChooser(intent, LocaleController.getString(R.string.ShareFile)), 500);
            outputFile.deleteOnExit();
        } catch (IOException | IllegalArgumentException e) {
            FileLog.e(e);
            sharePluginSafe(pluginId);
        }
    }

    private void sharePluginSafe(String pluginId) {
        BaseFragment lastFragment = LaunchActivity.getSafeLastFragment();
        if (lastFragment == null) {
            return;
        }
        File dir = new File(ApplicationLoader.applicationContext.getCacheDir(), "plugins-share");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        File pluginDir = getPluginDir(pluginId);
        boolean directoryPlugin = pluginDir != null && pluginDir.isDirectory();
        File outputFile = new File(dir, pluginId + (directoryPlugin ? PluginsConstants.PLUGINS_EXT_ELYX : PluginsConstants.PLUGINS_EXT));
        try {
            if (directoryPlugin) {
                if (!PluginArchiveHelper.zipTree(pluginDir, outputFile)) {
                    throw new IOException("Cannot pack plugin directory");
                }
            } else {
                copyFile(getPluginPath(pluginId), outputFile);
            }
            Uri uri = FileProvider.getUriForFile(lastFragment.getContext(), ApplicationLoader.getApplicationId() + ".provider", outputFile);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.setType("application/x-plugin");
            lastFragment.startActivityForResult(Intent.createChooser(intent, LocaleController.getString(R.string.ShareFile)), 500);
            outputFile.deleteOnExit();
        } catch (IOException | IllegalArgumentException e) {
            FileLog.e(e);
        }
    }

    @Override
    public void openInExternalApp(String pluginId) {
        BaseFragment lastFragment = LaunchActivity.getSafeLastFragment();
        if (lastFragment == null) {
            return;
        }
        File file = getPluginMainFile(pluginId);
        if (file != null && file.exists()) {
            PluginFileViewer.getInstance().open(lastFragment, file, pluginId + ".plugin");
        }
    }

    public void setDebuggerListener(PyObject debuggerListener) {
        this.debuggerListener = debuggerListener;
    }

    private static void copyFile(String sourcePath, File targetFile) throws IOException {
        try (FileInputStream input = new FileInputStream(sourcePath);
             FileOutputStream output = new FileOutputStream(targetFile)) {
            output.getChannel().transferFrom(input.getChannel(), 0L, input.getChannel().size());
        }
    }

    private static void copyFile(File sourceFile, File targetFile) throws IOException {
        try (FileInputStream input = new FileInputStream(sourceFile);
             FileOutputStream output = new FileOutputStream(targetFile, false)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            output.flush();
        }
    }

    private static void copyStream(InputStream input, File targetFile) throws IOException {
        File parent = targetFile.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        try (FileOutputStream output = new FileOutputStream(targetFile, false)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            output.flush();
        }
    }

    private static boolean moveFile(File sourceFile, File targetFile) {
        if (sourceFile == null || targetFile == null || !sourceFile.exists()) {
            return false;
        }
        File parent = targetFile.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        if (targetFile.exists() && !targetFile.delete()) {
            return false;
        }
        if (sourceFile.renameTo(targetFile)) {
            return true;
        }
        try {
            copyFile(sourceFile, targetFile);
            //noinspection ResultOfMethodCallIgnored
            sourceFile.delete();
            return true;
        } catch (Throwable t) {
            FileLog.e("Failed to move file " + sourceFile + " to " + targetFile, t);
            return false;
        }
    }

    public static class Updater {
        public static final int STATUS_IDLE = 0;
        public static final int STATUS_CHECKING = 1;
        public static final int STATUS_LATEST = 2;
        public static final int STATUS_DOWNLOADING = 3;
        public static final int STATUS_READY = 4;

        private static final java.util.regex.Pattern PYTHON_SDK_APP_VERSION_PATTERN =
                java.util.regex.Pattern.compile("^app_version(>=|<=|==)(.+)$");
        private static final java.util.regex.Pattern PYTHON_SDK_APP_VERSION_CODE_PATTERN =
                java.util.regex.Pattern.compile("^app_version_code(>=|<=|==)(.+)$");

        private static PythonSdkUpdateInfo lastUpdateInfo;
        private static long lastCheckUpdateTime = 0L;
        private static int downloadObserverTag;
        private static boolean isLoading;
        private static boolean appRestartScheduled;
        private static boolean notifyWhenChangeStatus = true;
        public static int status = STATUS_IDLE;
        public static final Runnable notifyRunnable = () ->
                NotificationCenter.getGlobalInstance().postNotificationNameOnUIThread(NotificationCenter.pluginsPySdkInfoChanged);

        public static int getStatus() {
            return status;
        }

        public static void setStatus(int newStatus) {
            status = newStatus;
        }

        public static boolean getNotifyWhenChangeStatus() {
            return notifyWhenChangeStatus;
        }

        public static void setNotifyWhenChangeStatus(boolean value) {
            notifyWhenChangeStatus = value;
        }

        public static class PythonSdkUpdateInfo extends TLRPC.TL_help_appUpdate {
            public TLRPC.Message message;
            public boolean available;
            public String channel;
            public String appVersion;
            public String appVersionOperator;
            public String appVersionCode;
            public String appVersionCodeOperator;
            public String abi;
            public String signature;

            public PythonSdkUpdateInfo() {
                clear();
            }

            public void clear() {
                message = null;
                available = false;
                can_not_skip = false;
                channel = null;
                version = null;
                appVersion = null;
                appVersionOperator = null;
                appVersionCode = null;
                appVersionCodeOperator = null;
                document = null;
                abi = null;
                signature = null;
            }

            public boolean canInstall() {
                boolean appVersionCompatible = appVersion == null || appVersionOperator == null
                        || isAppVersionCompatible(appVersionOperator, appVersion);
                boolean appVersionCodeCompatible = appVersionCode == null || appVersionCodeOperator == null
                        || isAppVersionCodeCompatible(appVersionCodeOperator, appVersionCode);
                boolean sdkVersionNewer = version == null || isSdkVersionNewer(version, "beta".equals(channel));
                return appVersionCompatible && appVersionCodeCompatible && sdkVersionNewer
                        && document != null
                        && abi != null && abi.equals(Build.SUPPORTED_ABIS[0]);
            }

            public TLRPC.Message getMessage() {
                return message;
            }

            public void setMessage(TLRPC.Message message) {
                this.message = message;
            }

            public String getChannel() {
                return channel;
            }

            public void setChannel(String channel) {
                this.channel = channel;
            }

            public void setAppVersion(String appVersion) {
                this.appVersion = appVersion;
            }

            public void setAppVersionOperator(String appVersionOperator) {
                this.appVersionOperator = appVersionOperator;
            }

            public void setAppVersionCode(String appVersionCode) {
                this.appVersionCode = appVersionCode;
            }

            public void setAppVersionCodeOperator(String appVersionCodeOperator) {
                this.appVersionCodeOperator = appVersionCodeOperator;
            }

            public void setAbi(String abi) {
                this.abi = abi;
            }

            public String getSignature() {
                return signature;
            }

            public void setSignature(String signature) {
                this.signature = signature;
            }
        }

        public static CharSequence getVersion() {
            String sdkVersion = (ExteraConfig.pluginsEngine && sdkInitialized) ? SDK_VERSION : null;
            boolean sdkBeta = SDK_BETA;
            if (sdkVersion == null) {
                File sdkDir = SDK_DIR;
                if (sdkDir == null) {
                    sdkDir = new File(new File(ApplicationLoader.getFilesDirFixed(), "chaquopy"), "plugins-sdk");
                }
                File vFile = new File(sdkDir, "v.txt");
                if (vFile.exists()) {
                    try (InputStream inputStream = new FileInputStream(vFile)) {
                        String content = readStreamFully(inputStream, MAX_SDK_VERSION_BYTES).trim();
                        sdkBeta = content.endsWith("|1");
                        int separator = content.indexOf('|');
                        sdkVersion = separator >= 0 ? content.substring(0, separator) : content;
                    } catch (IOException e) {
                        FileLog.e("Failed to read plugin SDK version file", e);
                    }
                }
            }
            if (sdkVersion == null) {
                return "SDK not unpacked";
            }
            return "v" + sdkVersion + (sdkBeta ? "-beta" : "");
        }

        public static CharSequence getStateString() {
            switch (getStatus()) {
                case STATUS_CHECKING:
                    return LocaleController.getString(R.string.CheckingForUpdates);
                case STATUS_LATEST:
                    return LocaleController.getString(R.string.LatestVersionInstalled) + " (" + getVersion() + ')';
                case STATUS_DOWNLOADING:
                    return LocaleController.getString(R.string.LoadingUpdate);
                case STATUS_READY:
                    return LocaleController.getString(R.string.RestartAppToTakeEffect);
                default:
                    return getVersion();
            }
        }

        public static void restartApp() {
            AndroidUtilities.runOnUIThread(() -> {
                if (appRestartScheduled || ApplicationLoader.applicationContext == null) {
                    return;
                }
                appRestartScheduled = true;
                try {
                    AppRestartHelper.triggerRebirth(ApplicationLoader.applicationContext,
                            new Intent(ApplicationLoader.applicationContext, LaunchActivity.class));
                } catch (Throwable t) {
                    appRestartScheduled = false;
                    FileLog.e("Failed to restart app for plugin SDK replacement", t);
                }
            });
        }

        public static boolean isRestartRequired() {
            return getPythonSdkUpdateFile().exists();
        }

        public static File getPythonSdkUpdateFile() {
            return new File(new File(ApplicationLoader.getFilesDirFixed(), "chaquopy"), "newSdk");
        }

        public static File getPythonCurrentSdkFile() {
            return new File(new File(ApplicationLoader.getFilesDirFixed(), "chaquopy"), "currentSdk");
        }

        public static File requestSdkFromApkFile() {
            return new File(new File(ApplicationLoader.getFilesDirFixed(), "chaquopy"), ".restoreSdk");
        }

        public static InputStream sdkFromApk() throws IOException {
            IOException lastError = null;
            for (String abi : Build.SUPPORTED_ABIS) {
                try {
                    return ApplicationLoader.applicationContext.getAssets()
                            .open("plugins_pysdk/sdk-" + abi + ".zip");
                } catch (IOException e) {
                    lastError = e;
                }
            }
            throw new IOException("No bundled plugin SDK for ABIs " + Arrays.toString(Build.SUPPORTED_ABIS), lastError);
        }

        public static boolean isSdkFromApk() {
            return new File(new File(ApplicationLoader.getFilesDirFixed(), "chaquopy"), ".currentSdkFromApk").exists()
                    || requestSdkFromApkFile().exists();
        }

        public static void setBuildFromApk(boolean fromApk) {
            File marker = new File(new File(ApplicationLoader.getFilesDirFixed(), "chaquopy"), ".currentSdkFromApk");
            if (marker.exists() && !fromApk) {
                deleteFileIfExists(marker);
            }
            if (!marker.exists() && fromApk) {
                touchFile(marker);
            }
        }

        public static void deleteSdkUpdateFile() {
            File updateFile = getPythonSdkUpdateFile();
            if (updateFile.exists()) {
                deleteFileIfExists(updateFile);
                updateStatus(STATUS_IDLE);
            }
        }

        public static void checkUpdates() {
            checkUpdates(false);
        }

        public static void checkUpdates(boolean force) {
            long now = System.currentTimeMillis();
            boolean busyOrBusyRecently = getStatus() == STATUS_CHECKING
                    && Math.abs(now - lastCheckUpdateTime) < TimeUnit.SECONDS.toMillis(6L);
            if (busyOrBusyRecently || getStatus() > STATUS_LATEST) {
                return;
            }
            if (!force) {
                boolean recentlyChecked = Math.abs(now - ExteraConfig.sdkUpdateScheduleTimestamp) < TimeUnit.HOURS.toMillis(1L);
                if (!ExteraConfig.pluginsEngine || ExteraConfig.pluginsSafeMode || recentlyChecked) {
                    return;
                }
            }
            ExteraConfig.sdkUpdateScheduleTimestamp = now;
            ExteraConfig.editor.putLong("sdkUpdateScheduleTimestamp", now).apply();
            updateStatus(STATUS_CHECKING);
            lastCheckUpdateTime = now;
            RemoteUtils.searchMessages("python_sdk", new TLRPC.TL_inputMessagesFilterDocument(), (messages, error) -> {
                PythonSdkUpdateInfo updateInfo = null;
                boolean handled = false;
                if (error != null) {
                    FileLog.e("Failed to search messages with sdk updates: " + error.text);
                } else if (messages != null && (updateInfo = parsePythonSdkUpdateResponse(messages)) != null) {
                    if (!ExteraConfig.pluginsPySdkAutoUpdate && !updateInfo.can_not_skip) {
                        BaseFragment safeLastFragment = LaunchActivity.getSafeLastFragment();
                        if (safeLastFragment != null) {
                            PythonSdkUpdateInfo finalUpdateInfo = updateInfo;
                            AndroidUtilities.runOnUIThread(() -> safeLastFragment.showDialog(
                                    new PythonSdkUpdateDialog(safeLastFragment.getParentActivity(), finalUpdateInfo, safeLastFragment.getCurrentAccount())));
                        }
                        handled = true;
                    }
                    if (!handled) {
                        savePythonSdkArchive(updateInfo.getMessage(), updateInfo.document);
                        handled = true;
                    }
                }
                if (!handled) {
                    updateStatus(STATUS_LATEST);
                }
            }, 3000);
        }

        public static void restoreSdkFromApk() {
            touchFile(requestSdkFromApkFile());
        }

        private static void touchFile(File file) {
            try {
                File parent = file.getParentFile();
                if (parent != null && !parent.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    parent.mkdirs();
                }
                if (!file.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    file.createNewFile();
                }
            } catch (Throwable t) {
                FileLog.e(t);
            }
        }

        private static void updateStatus(int newStatus) {
            setStatus(newStatus);
            if (getNotifyWhenChangeStatus()) {
                AndroidUtilities.cancelRunOnUIThread(notifyRunnable);
                AndroidUtilities.runOnUIThread(notifyRunnable, newStatus == STATUS_CHECKING ? 0L : 600L);
            }
        }

        public static PythonSdkUpdateInfo parsePythonSdkUpdateResponse(TLRPC.messages_Messages res) {
            PythonSdkUpdateInfo updateInfo = new PythonSdkUpdateInfo();
            for (TLRPC.Message message : res.messages) {
                if (!(message instanceof TLRPC.TL_message)) {
                    continue;
                }
                TLRPC.TL_message tlMessage = (TLRPC.TL_message) message;
                if (TextUtils.isEmpty(tlMessage.message) || !(tlMessage.media instanceof TLRPC.TL_messageMediaDocument)) {
                    continue;
                }
                String text = tlMessage.message;
                boolean containsStable = text.contains("python_sdk_stable");
                boolean containsBeta = text.contains("python_sdk_beta");
                if (!containsStable && !containsBeta) {
                    continue;
                }
                if (containsBeta && !ExteraConfig.pluginsPySdkBetaVersions) {
                    continue;
                }
                StringBuilder textBuilder = new StringBuilder();
                boolean parsing = false;
                for (String rawLine : text.split("\n")) {
                    String line = rawLine.trim();
                    if (TextUtils.isEmpty(line) && !parsing) {
                        continue;
                    }
                    if (line.startsWith("python_sdk_")) {
                        updateInfo.setChannel(containsBeta ? "beta" : "stable");
                        parsing = true;
                    } else if (parsing) {
                        java.util.regex.Matcher versionMatcher = PYTHON_SDK_APP_VERSION_PATTERN.matcher(line);
                        if (versionMatcher.matches()) {
                            updateInfo.setAppVersionOperator(versionMatcher.group(1));
                            String group = versionMatcher.group(2);
                            updateInfo.setAppVersion(group != null ? group.trim() : null);
                            continue;
                        }
                        java.util.regex.Matcher versionCodeMatcher = PYTHON_SDK_APP_VERSION_CODE_PATTERN.matcher(line);
                        if (versionCodeMatcher.matches()) {
                            updateInfo.setAppVersionCodeOperator(versionCodeMatcher.group(1));
                            String group = versionCodeMatcher.group(2);
                            updateInfo.setAppVersionCode(group != null ? group.trim() : null);
                            continue;
                        }
                        String[] parts = line.split("=", 2);
                        if (parts.length == 2) {
                            String key = parts[0].trim();
                            String value = parts[1].trim();
                            if ("version".equals(key)) {
                                updateInfo.version = value;
                            } else if ("abi".equals(key)) {
                                updateInfo.setAbi(value);
                            } else if ("signature".equals(key)) {
                                updateInfo.setSignature(value);
                            } else if ("can_not_skip".equals(key)) {
                                updateInfo.can_not_skip = Boolean.parseBoolean(value);
                            }
                        }
                    } else {
                        textBuilder.append(line).append("\n");
                    }
                }
                updateInfo.document = tlMessage.media.document;
                if (!updateInfo.canInstall()) {
                    updateInfo.clear();
                } else {
                    updateInfo.text = textBuilder.toString();
                    ArrayList<TLRPC.MessageEntity> entities = new ArrayList<>();
                    for (TLRPC.MessageEntity entity : tlMessage.entities) {
                        if (!(entity instanceof TLRPC.TL_messageEntityPre)) {
                            entities.add(entity);
                        }
                    }
                    updateInfo.entities = entities;
                    updateInfo.setMessage(message);
                }
            }
            if (updateInfo.getMessage() == null) {
                return null;
            }
            updateInfo.available = updateInfo.document != null && !TextUtils.isEmpty(updateInfo.version);
            lastUpdateInfo = updateInfo;
            return updateInfo;
        }

        public static boolean isSdkVersionNewer(String remoteVersion, boolean isBeta) {
            if (!ExteraConfig.pluginsPySdkBetaVersions && SDK_BETA) {
                return !isBeta;
            }
            return SDK_VERSION != null && AppUtils.compareVersions(">", remoteVersion, SDK_VERSION);
        }

        public static boolean isAppVersionCompatible(String operator, String targetVersion) {
            return AppUtils.compareVersions(operator, BuildVars.BUILD_VERSION_STRING, targetVersion);
        }

        public static boolean isAppVersionCodeCompatible(String operator, String targetVersion) {
            return AppUtils.compareVersions(operator, BuildConfig.VERSION_CODE, Integer.parseInt(targetVersion));
        }

        public static String hashBytes(InputStream inputStream) {
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-1");
                byte[] buffer = new byte[1048576];
                int read;
                while ((read = inputStream.read(buffer)) > 0) {
                    digest.update(buffer, 0, read);
                }
                StringBuilder result = new StringBuilder(digest.getDigestLength() * 2);
                for (byte value : digest.digest()) {
                    result.append(String.format("%02x", value & 0xff));
                }
                inputStream.close();
                return result.toString();
            } catch (IOException | NoSuchAlgorithmException e) {
                FileLog.e(e);
                return null;
            }
        }

        public static void zipFolder(File sourceDir, File zipFile) {
            try (java.util.zip.ZipOutputStream outputStream =
                         new java.util.zip.ZipOutputStream(new FileOutputStream(zipFile))) {
                zipFolderRecursive(sourceDir, sourceDir, outputStream);
            } catch (IOException e) {
                FileLog.e("Failed to zip folder " + sourceDir + " to " + zipFile, e);
            }
        }

        private static void zipFolderRecursive(File baseDir, File dir, java.util.zip.ZipOutputStream outputStream) throws IOException {
            File[] files = dir.listFiles();
            if (files == null) {
                return;
            }
            String basePath = baseDir.getCanonicalPath();
            for (File file : files) {
                String relative = file.getCanonicalPath().substring(basePath.length());
                while (relative.startsWith("/") || relative.startsWith("\\")) {
                    relative = relative.substring(1);
                }
                if (file.isDirectory()) {
                    zipFolderRecursive(baseDir, file, outputStream);
                } else {
                    outputStream.putNextEntry(new java.util.zip.ZipEntry(relative));
                    try (FileInputStream inputStream = new FileInputStream(file)) {
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = inputStream.read(buffer)) != -1) {
                            outputStream.write(buffer, 0, read);
                        }
                    }
                    outputStream.closeEntry();
                }
            }
        }

        private static void copyArchiveToPluginsDirectory(TLRPC.Document document, boolean autoRestartEngine) {
            File updateFile = getPythonSdkUpdateFile();
            try {
                File pathToAttach = FileLoader.getInstance(UserConfig.selectedAccount).getPathToAttach(document);
                if (pathToAttach == null || !pathToAttach.exists()) {
                    throw new IOException("Downloaded Python SDK archive is missing");
                }
                PythonSdkUpdateInfo updateInfo = lastUpdateInfo;
                if (!SdkSignature.verify(updateInfo != null ? updateInfo.version : null, updateInfo != null ? updateInfo.abi : null, pathToAttach, updateInfo != null ? updateInfo.signature : null)) {
                    throw new IOException("Python SDK archive failed signature verification");
                }
                copyFile(pathToAttach, updateFile);
                if (autoRestartEngine) {
                    restartApp();
                } else {
                    updateStatus(STATUS_READY);
                }
            } catch (IOException e) {
                FileLog.e("Failed to copy plugins-sdk file", e);
                updateStatus(STATUS_LATEST);
            } catch (Exception e2) {
                FileLog.e("Failed to copy plugins-sdk file", e2);
                updateStatus(STATUS_LATEST);
            } finally {
                isLoading = false;
            }
        }

        public static void savePythonSdkArchive(TLRPC.Message msg, TLRPC.Document document) {
            savePythonSdkArchive(msg, document, false);
        }

        @SuppressWarnings("unused")
        public static void savePythonSdkArchive(TLRPC.Message msg, TLRPC.Document document, boolean autoRestartEngine) {
            if (isLoading || msg == null || document == null) {
                return;
            }
            MessageObject messageObject = new MessageObject(UserConfig.selectedAccount, msg, false, true);
            isLoading = true;
            updateStatus(STATUS_DOWNLOADING);
            if (!messageObject.mediaExists) {
                downloadObserverTag = DownloadController.getInstance(UserConfig.selectedAccount).generateObserverTag();
                FileLoader.getInstance(UserConfig.selectedAccount).loadFile(document, messageObject, FileLoader.PRIORITY_NORMAL, 0);
                DownloadController.getInstance(UserConfig.selectedAccount).addLoadingFileObserver(
                        FileLoader.getAttachFileName(document), messageObject, new DownloadController.FileDownloadProgressListener() {
                            @Override
                            public void onFailedDownload(String fileName, boolean canceled) {
                                FileLog.e("Failed to load plugins-sdk file");
                                isLoading = false;
                                updateStatus(STATUS_LATEST);
                            }

                            @Override
                            public void onSuccessDownload(String fileName) {
                                copyArchiveToPluginsDirectory(document, autoRestartEngine);
                            }

                            @Override
                            public void onProgressDownload(String fileName, long downloadSize, long totalSize) {
                            }

                            @Override
                            public void onProgressUpload(String fileName, long downloadSize, long totalSize, boolean isEncrypted) {
                            }

                            @Override
                            public int getObserverTag() {
                                return downloadObserverTag;
                            }
                        });
                return;
            }
            copyArchiveToPluginsDirectory(document, autoRestartEngine);
        }
    }

    private static String stackTraceToString(Throwable throwable) {
        if (throwable == null) {
            return null;
        }
        StringWriter writer = new StringWriter();
        throwable.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}
