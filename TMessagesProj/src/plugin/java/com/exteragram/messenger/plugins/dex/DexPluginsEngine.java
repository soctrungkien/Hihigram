package com.exteragram.messenger.plugins.dex;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.TextUtils;

import androidx.core.content.FileProvider;

import com.exteragram.messenger.plugins.Plugin;
import com.exteragram.messenger.plugins.PluginStrings;
import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.PythonPluginsEngine;
import com.exteragram.messenger.plugins.hooks.PluginsHooks;
import com.exteragram.messenger.plugins.models.SettingItem;
import com.exteragram.messenger.plugins.ui.components.InstallPluginBottomSheet;
import com.exteragram.messenger.plugins.ui.components.PluginFileViewer;
import com.exteragram.messenger.plugins.utils.PluginArchiveHelper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.LaunchActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dalvik.system.DexClassLoader;

/**
 * Engine for compiled (.dex) plugins.
 *
 * <p>A DEX plugin is a single dex payload (installed as {@code plugins/<id>.dex}) or a directory
 * ({@code plugins/<id>/classes.dex} plus optional assets). It implements {@link DexPlugin}; the
 * entry class is discovered by reading the DEX class definitions, never by scanning every class
 * at runtime. Hooks registered through {@link DexPluginContext} are stored in the shared
 * {@link PluginsController} hook registry, so disabling the plugin removes them through
 * {@link com.exteragram.messenger.plugins.hooks.XposedHookRecord}.</p>
 */
public final class DexPluginsEngine implements PluginsController.PluginsEngine {

    public static final DexPluginsEngine INSTANCE = new DexPluginsEngine();

    private static final String DEX_EXT = PluginsConstants.PLUGINS_EXT_DEX;
    private static final String ENTRY_INTERFACE_DESCRIPTOR =
            DexFileInspector.classToDescriptor(DexPlugin.class.getName());

    private final ConcurrentHashMap<String, DexPlugin> instances = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, DexClassLoader> classLoaders = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, DexPluginContext> contexts = new ConcurrentHashMap<>();

    private DexPluginsEngine() {
    }

    // ---- files ----------------------------------------------------------------

    /** True when the file content is a DEX payload, whatever its extension. */
    public static boolean isDexPayload(File file) {
        if (file == null || !file.isFile()) {
            return false;
        }
        try (InputStream input = new FileInputStream(file)) {
            byte[] magic = new byte[8];
            int read = input.read(magic);
            return read == 8 && magic[0] == 'd' && magic[1] == 'e' && magic[2] == 'x' && magic[3] == '\n';
        } catch (Throwable t) {
            return false;
        }
    }

    /** The dex payload of a file or plugin directory, or null. */
    public static File resolveDexFile(File source) {
        if (source == null) {
            return null;
        }
        if (source.isFile()) {
            return isDexPayload(source) ? source : null;
        }
        if (!source.isDirectory()) {
            return null;
        }
        for (String name : new String[]{"plugin.dex", "classes.dex", "main.dex"}) {
            File candidate = new File(source, name);
            if (isDexPayload(candidate)) {
                return candidate;
            }
        }
        File[] children = source.listFiles();
        if (children == null) {
            return null;
        }
        Arrays.sort(children, (a, b) -> a.getName().compareTo(b.getName()));
        for (File child : children) {
            if (child.isFile() && child.getName().toLowerCase(Locale.ROOT).endsWith(DEX_EXT)
                    && isDexPayload(child)) {
                return child;
            }
        }
        return null;
    }

    private static boolean hasPythonMain(File dir) {
        return PythonPluginsEngine.isPluginDirectory(dir);
    }

    private static String pluginIdFor(File source) {
        String name = source.getName();
        if (source.isDirectory()) {
            return name;
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    @Override
    public boolean isPlugin(File file) {
        if (file == null) {
            return false;
        }
        if (file.isDirectory()) {
            return resolveDexFile(file) != null && !hasPythonMain(file);
        }
        String lower = file.getName().toLowerCase(Locale.ROOT);
        if (lower.endsWith(DEX_EXT)) {
            // Extension decides here (catalog probes use non-existent names); the payload
            // itself is verified when the plugin is installed or loaded.
            return true;
        }
        // Imported files keep a temporary .plugin name: recognize the payload itself.
        return isDexPayload(file);
    }

    @Override
    public boolean canOpenInExternalApp() {
        // A compiled dex has no readable source to show in the text viewer.
        return false;
    }

    @Override
    public boolean isEngineAvailable() {
        return true;
    }

    @Override
    public void checkDevServer() {
    }

    // ---- metadata ---------------------------------------------------------------

    private JSONObject readSidecar(File source) {
        File sidecar = null;
        if (source.isFile()) {
            String name = source.getName();
            int dot = name.lastIndexOf('.');
            sidecar = new File(source.getParentFile(), (dot > 0 ? name.substring(0, dot) : name) + ".json");
        } else if (source.isDirectory()) {
            sidecar = new File(source, "plugin.json");
            if (!sidecar.isFile()) {
                sidecar = new File(source, "manifest.json");
            }
        }
        if (sidecar == null || !sidecar.isFile()) {
            return null;
        }
        try {
            return new JSONObject(new String(java.nio.file.Files.readAllBytes(sidecar.toPath()),
                    java.nio.charset.StandardCharsets.UTF_8));
        } catch (Throwable t) {
            FileLog.e("DEX plugin: bad sidecar " + sidecar, t);
            return null;
        }
    }

    private static List<String> stringList(JSONObject json, String key) {
        List<String> result = new ArrayList<>();
        if (json == null) {
            return result;
        }
        JSONArray array = json.optJSONArray(key);
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                String value = array.optString(i, null);
                if (!TextUtils.isEmpty(value)) {
                    result.add(value);
                }
            }
        } else {
            String value = json.optString(key, null);
            if (!TextUtils.isEmpty(value)) {
                for (String part : value.split(",")) {
                    if (!TextUtils.isEmpty(part.trim())) {
                        result.add(part.trim());
                    }
                }
            }
        }
        return result;
    }

    /** Metadata available without calling the plugin entry point (sidecar + dex header). */
    private Plugin readStaticMetadata(File source) {
        File dex = resolveDexFile(source);
        if (dex == null) {
            return null;
        }
        String fallbackId = pluginIdFor(source);
        JSONObject sidecar = readSidecar(source);
        String id = sidecar != null ? sidecar.optString("id", fallbackId) : fallbackId;
        String name = sidecar != null ? sidecar.optString("name", id) : id;
        String version = sidecar != null ? sidecar.optString("version", "1.0") : "1.0";
        String author = sidecar != null ? sidecar.optString("author", null) : null;
        String description = sidecar != null ? sidecar.optString("description", null) : null;
        List<String> requirements = stringList(sidecar, "requirements");
        List<String> permissions = stringList(sidecar, "permissions");
        boolean permissionsDeclared = sidecar != null && sidecar.has("permissions");
        if (sidecar == null || !sidecar.has("id")) {
            // The real id/name live in the entry class; read them once without onLoad.
            DexPlugin runtime = instantiateMetadata(source, dex, fallbackId);
            if (runtime != null) {
                id = TextUtils.isEmpty(runtime.getId()) ? id : runtime.getId();
                name = TextUtils.isEmpty(runtime.getName()) ? name : runtime.getName();
                version = runtime.getVersion();
                author = runtime.getAuthor();
                description = runtime.getDescription();
                List<String> runtimePermissions = runtime.getPermissions();
                if (runtimePermissions != null) {
                    permissions = runtimePermissions;
                    permissionsDeclared = !runtimePermissions.isEmpty();
                }
            }
        }
        Plugin plugin = new Plugin(id, name);
        plugin.setEngine(PluginsConstants.DEX);
        plugin.setVersion(version);
        plugin.setAuthor(TextUtils.isEmpty(author) ? LocaleController.getString(R.string.PluginNoAuthor) : author);
        plugin.setDescription(TextUtils.isEmpty(description) ? LocaleController.getString(R.string.PluginNoDescription) : description);
        plugin.setRequirements(requirements);
        plugin.permissions = app.exteraless.plugins.PluginPermissions.sanitize(permissions);
        plugin.permissionsDeclared = permissionsDeclared;
        plugin.setEnabled(PluginsController.getInstance().preferences != null
                && PluginsController.getInstance().preferences.getBoolean(
                PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + id, false));
        return plugin;
    }

    private DexClassLoader createLoader(File dex) throws Exception {
        File optimizedDir = new File(ApplicationLoader.applicationContext.getCodeCacheDir(), "plugins_dex");
        if (!optimizedDir.exists() && !optimizedDir.mkdirs()) {
            throw new Exception("Cannot create the DEX optimization directory");
        }
        String path = dex != null && dex.isDirectory() ? resolveDexPath(dex) : dex.getAbsolutePath();
        return new DexClassLoader(path, optimizedDir.getAbsolutePath(), null,
                DexPluginsEngine.class.getClassLoader());
    }

    /** Colon-separated list of every dex in a directory, for multi-dex plugins. */
    private static String resolveDexPath(File source) {
        List<File> dexFiles = new ArrayList<>();
        collectDexFiles(source, dexFiles, 0);
        StringBuilder path = new StringBuilder();
        for (File dex : dexFiles) {
            if (path.length() > 0) {
                path.append(File.pathSeparator);
            }
            path.append(dex.getAbsolutePath());
        }
        return path.toString();
    }

    private static void collectDexFiles(File file, List<File> out, int depth) {
        if (file == null || depth > 4) {
            return;
        }
        if (file.isFile()) {
            if (file.getName().toLowerCase(Locale.ROOT).endsWith(DEX_EXT) && isDexPayload(file)) {
                out.add(file);
            }
            return;
        }
        File[] children = file.listFiles();
        if (children == null) {
            return;
        }
        Arrays.sort(children, (a, b) -> a.getName().compareTo(b.getName()));
        for (File child : children) {
            collectDexFiles(child, out, depth + 1);
        }
    }

    private DexPlugin instantiateMetadata(File source, File dex, String fallbackId) {
        try {
            DexClassLoader loader = createLoader(source);
            String entry = findEntryClass(source, dex, fallbackId, loader);
            if (entry == null) {
                return null;
            }
            Class<?> clazz = Class.forName(entry, true, loader);
            if (!DexPlugin.class.isAssignableFrom(clazz)) {
                return null;
            }
            return (DexPlugin) clazz.getDeclaredConstructor().newInstance();
        } catch (Throwable t) {
            FileLog.e("DEX plugin: cannot read entry metadata of " + source, t);
            return null;
        }
    }

    public PluginsController.PluginValidationResult validateDexPlugin(File source) {
        File dex = resolveDexFile(source);
        if (dex == null) {
            return new PluginsController.PluginValidationResult(null, "Not a DEX plugin.");
        }
        try {
            List<File> dexFiles = new ArrayList<>();
            collectDexFiles(source, dexFiles, 0);
            if (dexFiles.isEmpty()) {
                dexFiles.add(dex);
            }
            for (File payload : dexFiles) {
                DexFileInspector.open(payload);
            }
        } catch (Throwable t) {
            return new PluginsController.PluginValidationResult(null, "Corrupt DEX: " + t.getMessage());
        }
        Plugin plugin = readStaticMetadata(source);
        if (plugin == null) {
            return new PluginsController.PluginValidationResult(null, "Cannot read DEX metadata.");
        }
        return new PluginsController.PluginValidationResult(plugin, null);
    }

    // ---- lifecycle ----------------------------------------------------------------

    @Override
    public void init(Runnable runnable) {
        PluginsController.runOnPluginsQueue(() -> {
            try {
                File pluginsDir = PluginsController.getInstance().pluginsDir;
                File[] entries = pluginsDir != null ? pluginsDir.listFiles() : null;
                if (entries != null) {
                    for (File entry : entries) {
                        if (entry.getName().startsWith(".") || entry.getName().equals("__pycache__")) {
                            continue;
                        }
                        if (!isPlugin(entry)) {
                            continue;
                        }
                        String id = pluginIdFor(entry);
                        Plugin metadata = readStaticMetadata(entry);
                        if (metadata == null) {
                            continue;
                        }
                        if (!TextUtils.equals(id, metadata.getId())) {
                            id = metadata.getId();
                        }
                        Plugin existing = PluginsController.getInstance().plugins.get(id);
                        if (existing == null) {
                            PluginsController.getInstance().plugins.put(id, metadata);
                        }
                        boolean enabled = PluginsController.getInstance().preferences != null
                                && PluginsController.getInstance().preferences.getBoolean(
                                PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + id, false);
                        if (enabled && !com.exteragram.messenger.ExteraConfig.pluginsSafeMode) {
                            try {
                                loadPlugin(id);
                            } catch (Throwable t) {
                                FileLog.e("DEX plugin " + id + " failed to load", t);
                                Plugin failed = PluginsController.getInstance().plugins.get(id);
                                if (failed == null) {
                                    failed = metadata;
                                }
                                failed.setError(t);
                                failed.setEnabled(false);
                            }
                        }
                    }
                }
                PluginsController.getInstance().notifyPluginsChanged();
            } catch (Throwable t) {
                FileLog.e("DEX plugin engine init failed", t);
            } finally {
                if (runnable != null) {
                    AndroidUtilities.runOnUIThread(runnable);
                }
            }
        });
    }

    private void loadPlugin(String pluginId) throws Exception {
        Plugin plugin = PluginsController.getInstance().plugins.get(pluginId);
        if (plugin == null) {
            throw new Exception("Plugin not found: " + pluginId);
        }
        if (instances.containsKey(pluginId)) {
            return;
        }
        File source = findInstalledSource(pluginId);
        File dex = resolveDexFile(source);
        if (dex == null) {
            throw new Exception("DEX payload not found for " + pluginId);
        }
        File optimizedDir = new File(ApplicationLoader.applicationContext.getCodeCacheDir(), "plugins_dex");
        if (!optimizedDir.exists() && !optimizedDir.mkdirs()) {
            throw new Exception("Cannot create the DEX optimization directory");
        }
        DexClassLoader loader = createLoader(source);
        String entry = findEntryClass(source, dex, pluginId, loader);
        if (entry == null) {
            throw new Exception("No DexPlugin entry point found in " + dex.getName());
        }
        Class<?> clazz = Class.forName(entry, true, loader);
        if (!DexPlugin.class.isAssignableFrom(clazz)) {
            throw new Exception("Entry point " + entry + " does not implement DexPlugin");
        }
        DexPlugin instance = (DexPlugin) clazz.getDeclaredConstructor().newInstance();
        String declaredId = instance.getId();
        if (!TextUtils.isEmpty(declaredId) && !TextUtils.equals(declaredId, pluginId)) {
            throw new Exception("Plugin id mismatch: expected " + pluginId + " but the DEX declares " + declaredId);
        }
        Plugin metadata = PluginsController.getInstance().plugins.get(pluginId);
        if (metadata != null) {
            metadata.setName(TextUtils.isEmpty(instance.getName()) ? pluginId : instance.getName());
            metadata.setVersion(instance.getVersion());
            metadata.setAuthor(instance.getAuthor());
            metadata.setDescription(instance.getDescription());
            List<String> permissions = instance.getPermissions();
            metadata.permissions = app.exteraless.plugins.PluginPermissions.sanitize(permissions);
            metadata.permissionsDeclared = permissions != null && !permissions.isEmpty();
            metadata.setRequirements(instance.getRequirements());
        }
        DexPluginContext context = new DexPluginContext(pluginId,
                source != null && source.isDirectory() ? source : source.getParentFile(), loader);
        PluginsController.getInstance().watchdog.onPluginExecutionStarted(pluginId);
        try {
            instance.onLoad(context);
        } catch (Throwable t) {
            PluginsController.getInstance().cleanupPlugin(pluginId);
            throw t;
        } finally {
            PluginsController.getInstance().watchdog.onPluginExecutionFinished(pluginId);
        }
        instances.put(pluginId, instance);
        contexts.put(pluginId, context);
        classLoaders.put(pluginId, loader);
        if (metadata != null) {
            metadata.setError(null);
            metadata.setEnabled(true);
        }
        FileLog.d("DEX plugin loaded: " + pluginId + " (" + entry + ")");
        try {
            java.util.Map<String, List<String>> capabilities =
                    app.exteraless.plugins.PluginCapabilityScan.load(pluginId);
            List<String> dexInfo = new ArrayList<>();
            dexInfo.add("size:" + dex.length());
            dexInfo.add("loaded:yes");
            dexInfo.add("class:" + entry);
            capabilities.put(app.exteraless.plugins.PluginCapabilityScan.KEY_DEX, dexInfo);
            app.exteraless.plugins.PluginCapabilityScan.store(pluginId, capabilities);
        } catch (Throwable t) {
            FileLog.e("DEX plugin: cannot store dex info", t);
        }
    }

    private File findInstalledSource(String pluginId) {
        File pluginsDir = PluginsController.getInstance().pluginsDir;
        if (pluginsDir == null) {
            return null;
        }
        File dir = new File(pluginsDir, pluginId);
        if (dir.isDirectory()) {
            return dir;
        }
        File dex = new File(pluginsDir, pluginId + DEX_EXT);
        if (dex.isFile()) {
            return dex;
        }
        // Legacy installs may keep the payload under a different name.
        File[] entries = pluginsDir.listFiles();
        if (entries != null) {
            for (File entry : entries) {
                if (entry.getName().startsWith(".") || !isPlugin(entry)) {
                    continue;
                }
                Plugin metadata = readStaticMetadata(entry);
                if (metadata != null && pluginId.equals(metadata.getId())) {
                    return entry;
                }
            }
        }
        return null;
    }

    private String findEntryClass(File source, File dex, String pluginId, DexClassLoader loader) {
        JSONObject sidecar = readSidecar(source);
        String entry = sidecar != null ? sidecar.optString("entry", null) : null;
        if (!TextUtils.isEmpty(entry)) {
            return entry;
        }
        List<File> dexFiles = new ArrayList<>();
        collectDexFiles(source, dexFiles, 0);
        if (dexFiles.isEmpty()) {
            dexFiles.add(dex);
        }
        for (File payload : dexFiles) {
            entry = DexFileInspector.findEntryClass(payload, ENTRY_INTERFACE_DESCRIPTOR, pluginId);
            if (entry != null) {
                return entry;
            }
        }
        // Last resort: load candidate classes without initializing them and look for the
        // interface. Bounded so a huge dex cannot stall startup.
        try {
            int checked = 0;
            for (File payload : dexFiles) {
                DexFileInspector inspector = DexFileInspector.open(payload);
                for (String descriptor : inspector.classDescriptors()) {
                    if (checked++ > 2000) {
                        break;
                    }
                    String className = DexFileInspector.descriptorToClassName(descriptor);
                    try {
                        Class<?> clazz = Class.forName(className, false, loader);
                        if (DexPlugin.class.isAssignableFrom(clazz)) {
                            return className;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable t) {
            FileLog.e("DEX plugin: entry point scan failed", t);
        }
        return null;
    }

    private void unloadPlugin(String pluginId) {
        DexPlugin instance = instances.remove(pluginId);
        contexts.remove(pluginId);
        if (instance != null) {
            PluginsController.getInstance().watchdog.onPluginExecutionStarted(pluginId);
            try {
                instance.onUnload();
            } catch (Throwable t) {
                FileLog.e("DEX plugin " + pluginId + ": onUnload failed", t);
            } finally {
                PluginsController.getInstance().watchdog.onPluginExecutionFinished(pluginId);
            }
        }
        PluginsController.getInstance().cleanupPlugin(pluginId);
        classLoaders.remove(pluginId);
        Plugin plugin = PluginsController.getInstance().plugins.get(pluginId);
        if (plugin != null) {
            plugin.setEnabled(false);
        }
    }

    @Override
    public void setPluginEnabled(String pluginId, boolean enabled, org.telegram.messenger.Utilities.Callback<String> callback) {
        String error = null;
        try {
            Plugin plugin = PluginsController.getInstance().plugins.get(pluginId);
            if (plugin == null) {
                throw new Exception("Plugin not found: " + pluginId);
            }
            if (enabled && com.exteragram.messenger.ExteraConfig.pluginsSafeMode) {
                plugin.setError(null);
                plugin.setEnabled(true);
            } else if (enabled) {
                loadPlugin(pluginId);
                plugin.setError(null);
                plugin.setEnabled(true);
            } else {
                unloadPlugin(pluginId);
            }
            PluginsController.getInstance().preferences.edit()
                    .putBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId, enabled).apply();
        } catch (Throwable t) {
            FileLog.e("DEX plugin " + pluginId + ": failed to set enabled=" + enabled, t);
            Plugin plugin = PluginsController.getInstance().plugins.get(pluginId);
            if (plugin != null) {
                plugin.setError(t);
                plugin.setEnabled(false);
            }
            PluginsController.getInstance().preferences.edit()
                    .putBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId, false).apply();
            error = t.getMessage() != null ? t.getMessage() : t.getClass().getName();
        }
        PluginsController.getInstance().notifyPluginsChanged();
        if (callback != null) {
            String result = error;
            AndroidUtilities.runOnUIThread(() -> callback.run(result));
        }
    }

    @Override
    public void deletePlugin(String pluginId, org.telegram.messenger.Utilities.Callback<String> callback) {
        unloadPlugin(pluginId);
        File source = findInstalledSource(pluginId);
        if (source != null) {
            PluginArchiveHelper.deleteRecursive(source);
        }
        SharedPreferences legacy = legacySettings(pluginId);
        if (legacy != null) {
            legacy.edit().clear().apply();
        }
        app.exteraless.plugins.PluginPermissions.clear(pluginId);
        app.exteraless.plugins.PluginTrustLevel.clear(pluginId);
        app.exteraless.plugins.PluginCapabilityScan.clear(pluginId);
        PluginsController.getInstance().plugins.remove(pluginId);
        PluginsController.getInstance().preferences.edit()
                .remove(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + pluginId).apply();
        PluginsController.getInstance().notifyPluginsChanged();
        if (callback != null) {
            AndroidUtilities.runOnUIThread(() -> callback.run(null));
        }
    }

    @Override
    public void shutdown(Runnable runnable) {
        PluginsController.runOnPluginsQueue(() -> {
            for (String id : new ArrayList<>(instances.keySet())) {
                unloadPlugin(id);
            }
            if (runnable != null) {
                runnable.run();
            }
        });
    }

    // ---- settings ---------------------------------------------------------------

    private SharedPreferences legacySettings(String pluginId) {
        Context context = ApplicationLoader.applicationContext;
        if (context == null || TextUtils.isEmpty(pluginId)) {
            return null;
        }
        return context.getSharedPreferences(PluginsConstants.SETTINGS_PREFS_PREFIX + pluginId, Context.MODE_PRIVATE);
    }

    @Override
    public Object getPluginSetting(String pluginId, String key, Object defaultValue) {
        SharedPreferences prefs = legacySettings(pluginId);
        if (prefs == null) {
            return defaultValue;
        }
        Object value = prefs.getAll().get(key);
        return value != null ? value : defaultValue;
    }

    @Override
    public void setPluginSetting(String pluginId, String key, Object value) {
        SharedPreferences prefs = legacySettings(pluginId);
        if (prefs == null) {
            return;
        }
        SharedPreferences.Editor editor = prefs.edit();
        if (value instanceof Boolean) {
            editor.putBoolean(key, (Boolean) value);
        } else if (value instanceof Integer) {
            editor.putInt(key, (Integer) value);
        } else if (value instanceof Long) {
            editor.putLong(key, (Long) value);
        } else if (value instanceof Float) {
            editor.putFloat(key, (Float) value);
        } else {
            editor.putString(key, value != null ? value.toString() : null);
        }
        editor.apply();
    }

    @Override
    public Map<String, ?> getAllPluginSettings(String pluginId) {
        SharedPreferences prefs = legacySettings(pluginId);
        return prefs != null ? new LinkedHashMap<>(prefs.getAll()) : null;
    }

    @Override
    public void clearPluginSettings(String pluginId) {
        SharedPreferences prefs = legacySettings(pluginId);
        if (prefs != null) {
            prefs.edit().clear().apply();
        }
    }

    @Override
    public List<SettingItem> loadPluginSettings(String pluginId) {
        return null;
    }

    // ---- hooks / events -----------------------------------------------------------

    @Override
    public void executeOnAppEvent(String eventName) {
        for (Map.Entry<String, DexPlugin> entry : instances.entrySet()) {
            try {
                entry.getValue().onAppEvent(eventName);
            } catch (Throwable t) {
                FileLog.e("DEX plugin " + entry.getKey() + ": app event failed", t);
            }
        }
    }

    @Override
    public PluginsController.HookResult<TLObject> executePreRequestHook(String hookName, int account, TLObject request, String pluginId) {
        return new PluginsController.HookResult<>(request, false, false);
    }

    @Override
    public PluginsController.HookResult<PluginsHooks.PostRequestResult> executePostRequestHook(String hookName, int account, TLObject response, TLRPC.TL_error error, String pluginId) {
        return new PluginsController.HookResult<>(new PluginsHooks.PostRequestResult(response, error), false, false);
    }

    @Override
    public PluginsController.HookResult<TLRPC.Update> executeUpdateHook(String hookName, int account, TLRPC.Update update, String pluginId) {
        return new PluginsController.HookResult<>(update, false, false);
    }

    @Override
    public PluginsController.HookResult<TLRPC.Updates> executeUpdatesHook(String hookName, int account, TLRPC.Updates updates, String pluginId) {
        return new PluginsController.HookResult<>(updates, false, false);
    }

    @Override
    public PluginsController.HookResult<SendMessagesHelper.SendMessageParams> executeSendMessageHook(int account, SendMessagesHelper.SendMessageParams params, String pluginId) {
        return new PluginsController.HookResult<>(params, false, false);
    }

    // ---- install / share ------------------------------------------------------------

    @Override
    public void showInstallDialog(BaseFragment baseFragment, InstallPluginBottomSheet.PluginInstallParams params) {
        if (baseFragment == null || params == null || TextUtils.isEmpty(params.filePath)) {
            return;
        }
        File source = params.archiveDir != null ? new File(params.archiveDir) : new File(params.filePath);
        Activity activity = baseFragment.getParentActivity();
        if (activity == null) {
            return;
        }
        if (params.archiveDir == null && params.expectedSha256 != null) {
            String actual = PluginArchiveHelper.fileSha256(source);
            if (actual == null || !params.expectedSha256.equalsIgnoreCase(actual)) {
                BulletinFactory.of(baseFragment).createSimpleBulletin(R.raw.error,
                        PluginStrings.get(R.string.HihigramPluginIntegrityMismatch)).show();
                return;
            }
        }
        // Reading entry metadata instantiates classes: keep it off the UI thread.
        PluginsController.runOnPluginsQueue(() -> {
            PluginsController.PluginValidationResult validation = validateDexPlugin(source);
            AndroidUtilities.runOnUIThread(() -> {
                if (baseFragment.getParentActivity() == null || baseFragment.isFinishing()) {
                    return;
                }
                if (validation == null || validation.error != null || validation.plugin == null) {
                    String error = validation != null && validation.error != null ? validation.error : "Cannot read DEX plugin";
                    BulletinFactory.of(baseFragment).createSimpleBulletin(R.raw.error, error).show();
                    return;
                }
                Plugin plugin = validation.plugin;
                boolean updating = PluginsController.getInstance().plugins.containsKey(plugin.getId());
                StringBuilder message = new StringBuilder();
                if (!TextUtils.isEmpty(plugin.getDescription())) {
                    message.append(plugin.getDescription()).append("\n\n");
                }
                message.append("v").append(plugin.getVersion()).append(" • ").append(plugin.getAuthor());
                if (!plugin.permissions.isEmpty()) {
                    message.append("\n\n").append(LocaleController.getString(R.string.PluginPermissionsTitle))
                            .append(": ").append(TextUtils.join(", ", plugin.permissions));
                    if (plugin.permissions.contains(app.exteraless.plugins.PluginPermissions.HOOKS)
                            || plugin.permissions.contains(app.exteraless.plugins.PluginPermissions.NATIVE)) {
                        message.append("\n").append(LocaleController.getString(R.string.PluginPermissionsHooksWarning));
                    }
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(activity, baseFragment.getResourceProvider())
                        .setTitle(plugin.getName())
                        .setMessage(message)
                        .setPositiveButton(LocaleController.getString(updating ? R.string.UpdatePlugin : R.string.InstallPlugin),
                                (dialog, which) -> installDexPlugin(source, plugin, error -> {
                                    if (params.archiveDir != null) {
                                        PluginsController.runOnPluginsQueue(() ->
                                                PluginArchiveHelper.deleteRecursive(new File(params.archiveDir)));
                                    }
                                    if (error != null) {
                                        BulletinFactory.of(baseFragment).createSimpleBulletin(R.raw.error, error).show();
                                    }
                                }))
                        .setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                baseFragment.showDialog(builder.create());
            });
        });
    }

    /** Copies the DEX into the plugins dir, keeping the existing grants/settings of the same id. */
    public void installDexPlugin(File source, Plugin metadata, org.telegram.messenger.Utilities.Callback<String> callback) {
        PluginsController.runOnPluginsQueue(() -> {
            String error = null;
            File backup = null;
            boolean wasEnabled = false;
            try {
                File pluginsDir = PluginsController.getInstance().pluginsDir;
                String id = metadata.getId();
                File verifiedDex = resolveDexFile(source);
                if (verifiedDex == null) {
                    throw new Exception("Not a DEX plugin");
                }
                boolean directorySource = source.isDirectory();
                File oldDir = new File(pluginsDir, id);
                File oldPy = new File(pluginsDir, id + ".py");
                File oldDex = new File(pluginsDir, id + DEX_EXT);
                File target = directorySource ? oldDir : oldDex;
                boolean wasEnabledNow = PluginsController.getInstance().preferences != null
                        && PluginsController.getInstance().preferences.getBoolean(
                        PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + id, false);
                wasEnabled = wasEnabledNow;
                File existing = findInstalledSource(id);
                File settingsFile = new File(oldDir, "settings.json");
                if (existing != null || oldPy.isFile() || settingsFile.isFile()) {
                    backup = new File(pluginsDir, "." + id + ".install.backup");
                    PluginArchiveHelper.deleteRecursive(backup);
                    File payload = new File(backup, "payload");
                    if (existing != null) {
                        if (existing.isDirectory()) {
                            if (!PluginArchiveHelper.copyTree(existing, payload)) {
                                throw new Exception("Failed to back up the installed plugin");
                            }
                        } else {
                            copy(existing, payload);
                        }
                    } else if (oldPy.isFile()) {
                        copy(oldPy, payload);
                    }
                    if (settingsFile.isFile()) {
                        copy(settingsFile, new File(backup, "settings.json"));
                    }
                }
                PluginsController.PluginsEngine previousEngine = PluginsController.getInstance().getPluginEngine(id);
                if (previousEngine != null && previousEngine != this) {
                    previousEngine.setPluginEnabled(id, false, null);
                } else {
                    unloadPlugin(id);
                }
                // Replace whatever previous format was installed, but keep its settings/grants.
                if (oldDir.isDirectory()) {
                    migrateJsonSettingsToLegacy(id, new File(oldDir, "settings.json"));
                    PluginArchiveHelper.deleteRecursive(oldDir);
                }
                if (oldPy.isFile()) {
                    //noinspection ResultOfMethodCallIgnored
                    oldPy.delete();
                }
                if (oldDex.isFile()) {
                    //noinspection ResultOfMethodCallIgnored
                    oldDex.delete();
                }
                if (directorySource) {
                    if (!PluginArchiveHelper.copyTree(source, target)) {
                        throw new Exception("Failed to copy plugin files");
                    }
                } else {
                    copy(source, target);
                }
                PluginsController.getInstance().plugins.put(id, metadata);
                if (!app.exteraless.plugins.PluginPermissions.hasRecord(id)) {
                    app.exteraless.plugins.PluginPermissions.setGranted(id, metadata.permissions);
                }
                if (wasEnabled && !com.exteragram.messenger.ExteraConfig.pluginsSafeMode) {
                    loadPlugin(id);
                }
                if (PluginsController.getInstance().preferences != null) {
                    PluginsController.getInstance().preferences.edit()
                            .putBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + id, wasEnabled).apply();
                }
            } catch (Throwable t) {
                FileLog.e("DEX plugin install failed", t);
                error = t.getMessage() != null ? t.getMessage() : t.getClass().getName();
                if (backup != null && backup.exists()) {
                    try {
                        File pluginsDir = PluginsController.getInstance().pluginsDir;
                        String id = metadata.getId();
                        PluginArchiveHelper.deleteRecursive(new File(pluginsDir, id));
                        File dex = new File(pluginsDir, id + DEX_EXT);
                        if (dex.isFile()) {
                            //noinspection ResultOfMethodCallIgnored
                            dex.delete();
                        }
                        File payload = new File(backup, "payload");
                        if (payload.isDirectory()) {
                            PluginArchiveHelper.copyTree(payload, new File(pluginsDir, id));
                        } else if (payload.isFile()) {
                            File destination = payload.getName().endsWith(DEX_EXT)
                                    ? dex : new File(pluginsDir, id + ".py");
                            copy(payload, destination);
                        }
                        File settingsBackup = new File(backup, "settings.json");
                        if (settingsBackup.isFile()) {
                            File settingsDir = new File(pluginsDir, id);
                            if (!settingsDir.exists() && !settingsDir.mkdirs()) {
                                throw new Exception("Cannot restore the settings directory");
                            }
                            copy(settingsBackup, new File(settingsDir, "settings.json"));
                        }
                        if (PluginsController.getInstance().preferences != null) {
                            PluginsController.getInstance().preferences.edit()
                                    .putBoolean(PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + id, wasEnabled).apply();
                        }
                        if (wasEnabled) {
                            try {
                                if (payload.isFile() && !payload.getName().endsWith(DEX_EXT)) {
                                    PythonPluginsEngine.INSTANCE.setPluginEnabled(id, true, null);
                                } else {
                                    loadPlugin(id);
                                }
                            } catch (Throwable reloadError) {
                                t.addSuppressed(reloadError);
                            }
                        }
                    } catch (Throwable restoreError) {
                        t.addSuppressed(restoreError);
                    }
                }
            } finally {
                PluginArchiveHelper.deleteRecursive(backup);
                PluginsController.getInstance().notifyPluginsChanged();
                if (callback != null) {
                    String result = error;
                    AndroidUtilities.runOnUIThread(() -> callback.run(result));
                }
            }
        });
    }

    /** Moves a Python plugin's JSON settings into the legacy per-plugin preferences DEX uses. */
    private void migrateJsonSettingsToLegacy(String pluginId, File settingsFile) {
        if (settingsFile == null || !settingsFile.isFile()) {
            return;
        }
        SharedPreferences prefs = legacySettings(pluginId);
        if (prefs == null) {
            return;
        }
        try {
            JSONObject json = new JSONObject(new String(java.nio.file.Files.readAllBytes(settingsFile.toPath()),
                    java.nio.charset.StandardCharsets.UTF_8));
            SharedPreferences.Editor editor = prefs.edit();
            java.util.Iterator<String> keys = json.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                Object value = json.opt(key);
                if (value instanceof Boolean) {
                    editor.putBoolean(key, (Boolean) value);
                } else if (value instanceof Integer) {
                    editor.putInt(key, (Integer) value);
                } else if (value instanceof Long) {
                    editor.putLong(key, (Long) value);
                } else if (value instanceof Double || value instanceof Float) {
                    editor.putFloat(key, ((Number) value).floatValue());
                } else if (value != null && value != JSONObject.NULL) {
                    editor.putString(key, value.toString());
                }
            }
            editor.apply();
        } catch (Throwable t) {
            FileLog.e("DEX plugin: cannot migrate settings of " + pluginId, t);
        }
    }

    private static void copy(File source, File target) throws Exception {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new Exception("Cannot create " + parent);
        }
        try (InputStream input = new FileInputStream(source);
             OutputStream output = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            output.flush();
        }
    }

    @Override
    public void sharePlugin(String pluginId) {
        BaseFragment lastFragment = LaunchActivity.getSafeLastFragment();
        File source = findInstalledSource(pluginId);
        File dex = resolveDexFile(source);
        if (lastFragment == null || dex == null) {
            return;
        }
        try {
            File tempDir = new File(ApplicationLoader.getFilesDirFixed(), "temp");
            if (!tempDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                tempDir.mkdirs();
            }
            File output = source != null && source.isDirectory()
                    ? new File(tempDir, pluginId + PluginsConstants.PLUGINS_EXT_ELYX)
                    : new File(tempDir, pluginId + DEX_EXT);
            if (source != null && source.isDirectory()) {
                if (!PluginArchiveHelper.zipTree(source, output)) {
                    throw new Exception("Cannot pack plugin directory");
                }
            } else {
                copy(dex, output);
            }
            Uri uri = FileProvider.getUriForFile(lastFragment.getContext(),
                    ApplicationLoader.getApplicationId() + ".provider", output);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.setType("application/x-plugin");
            lastFragment.startActivityForResult(Intent.createChooser(intent,
                    LocaleController.getString(R.string.ShareFile)), 500);
            output.deleteOnExit();
        } catch (Throwable t) {
            FileLog.e("DEX plugin: share failed", t);
        }
    }

    @Override
    public void openInExternalApp(String pluginId) {
        BaseFragment lastFragment = LaunchActivity.getSafeLastFragment();
        File source = findInstalledSource(pluginId);
        File dex = resolveDexFile(source);
        if (lastFragment != null && dex != null) {
            PluginFileViewer.getInstance().open(lastFragment, dex, pluginId + DEX_EXT);
        }
    }

    @Override
    public String getPluginPath(String pluginId) {
        File source = findInstalledSource(pluginId);
        File dex = resolveDexFile(source);
        return dex != null ? dex.getAbsolutePath() : null;
    }

    @Override
    public void openPluginSettings(String pluginId, BaseFragment baseFragment) {
        // Compiled plugins draw their own settings through the context.
    }

    @Override
    public void openPluginSettings(Plugin plugin, BaseFragment baseFragment) {
    }

    @Override
    public void openPluginSetting(String pluginId, String settingId, BaseFragment baseFragment) {
    }

    @Override
    public void openPluginSetting(Plugin plugin, String settingId, BaseFragment baseFragment) {
    }

    @Override
    public Map<String, String> parsePluginMetadata(String filePath) {
        Map<String, String> result = new LinkedHashMap<>();
        if (filePath == null) {
            return result;
        }
        Plugin plugin = readStaticMetadata(new File(filePath));
        if (plugin != null) {
            result.put("id", plugin.getId());
            result.put("name", plugin.getName());
            result.put("version", plugin.getVersion());
            result.put("author", plugin.getAuthor());
            result.put("description", plugin.getDescription());
        }
        return result;
    }
}
