package app.exteraless.plugins;

import android.content.Context;
import android.content.SharedPreferences;

import com.exteragram.messenger.ExteraConfig;
import com.exteragram.messenger.plugins.Plugin;
import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.PythonPluginsEngine;
import com.exteragram.messenger.plugins.dex.DexPluginsEngine;
import com.exteragram.messenger.plugins.utils.PluginArchiveHelper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Backup and restore of the installed plugin payloads together with their settings and
 * permission grants.
 *
 * <p>The archive is a single zip with a {@code manifest.json} and one payload entry per
 * plugin: {@code plugins/<id>.py} for legacy Python plugins, {@code plugins/<id>.dex} for
 * compiled plugins, and {@code plugins/<id>.elyx} for directory plugins (the whole tree is
 * zipped with {@link PluginArchiveHelper#zipTree(File, File)}).</p>
 *
 * <p>Restore runs on the plugins queue. It unloads the plugin, replaces whatever payload
 * format was installed, restores the settings and grants from the manifest, and reloads
 * the plugin when it was enabled before the restore. Nothing here touches the UI; the
 * callback may be invoked on a background thread.</p>
 */
public final class PluginsBackup {

    public static final String EXTENSION = ".plugins.zip";

    private static final String MANIFEST = "manifest.json";
    private static final String FORMAT = "hihigram-plugins";
    private static final int FORMAT_VERSION = 1;

    private static final long MAX_MANIFEST_SIZE = 4L * 1024 * 1024;
    private static final long MAX_PAYLOAD_SIZE = 256L * 1024 * 1024;
    private static final int MAX_PLUGINS = 1000;

    private static final String EXT_PY = ".py";
    private static final String EXT_DEX = ".dex";
    private static final String EXT_ELYX = ".elyx";
    private static final String EXT_EAF = ".eaf";
    private static final String[] PAYLOAD_EXTENSIONS = {EXT_ELYX, EXT_EAF, EXT_PY, EXT_DEX};

    public interface ImportCallback {
        void onDone(int imported, int total);
    }

    private PluginsBackup() {
    }

    // ---------------------------------------------------------------------------------
    // Export
    // ---------------------------------------------------------------------------------

    /**
     * Packs every installed plugin payload with its settings and grants into a zip in the
     * cache directory. Returns {@code null} when nothing is installed or the archive
     * cannot be written.
     */
    public static File export() {
        if (ApplicationLoader.applicationContext == null) {
            return null;
        }
        PluginsController controller = PluginsController.getInstance();
        File pluginsDir = controller.pluginsDir;
        File cacheDir = AndroidUtilities.getCacheDir();
        if (pluginsDir == null || !pluginsDir.isDirectory() || cacheDir == null) {
            return null;
        }
        List<Plugin> plugins = new ArrayList<>(controller.getPlugins().values());
        Collections.sort(plugins, (a, b) -> {
            String left = a != null && a.getId() != null ? a.getId() : "";
            String right = b != null && b.getId() != null ? b.getId() : "";
            return left.compareTo(right);
        });

        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
        File out = new File(cacheDir, "hihigram-" + stamp + EXTENSION);
        File tempDir = new File(cacheDir, "plugins_export_" + stamp);
        if (!tempDir.isDirectory() && !tempDir.mkdirs()) {
            return null;
        }
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(out))) {
            JSONArray list = new JSONArray();
            for (Plugin plugin : plugins) {
                if (plugin == null || !isSafeId(plugin.getId())) {
                    continue;
                }
                String id = plugin.getId();
                Payload payload = findPayload(pluginsDir, id);
                if (payload == null) {
                    continue;
                }
                String entryName = "plugins/" + id + payload.extension;
                addPayload(zip, payload, entryName, tempDir);

                JSONObject item = new JSONObject();
                item.put("id", id);
                item.put("name", plugin.getDisplayName());
                item.put("version", plugin.getVersion() != null ? plugin.getVersion() : "1.0");
                item.put("enabled", isEnabled(controller, plugin));
                item.put("file", entryName);
                item.put("settings", readSettings(id));
                item.put("legacySettings", readLegacySettings(id));

                List<String> permissions = PluginPermissions.getStored(id);
                if (permissions == null) {
                    item.put("permissions", JSONObject.NULL);
                } else {
                    JSONArray array = new JSONArray();
                    for (String permission : permissions) {
                        array.put(permission);
                    }
                    item.put("permissions", array);
                }
                item.put("level", PluginTrustLevel.getLevel(id));
                list.put(item);
            }
            if (list.length() == 0) {
                throw new IOException("No installed plugin payloads to back up");
            }
            JSONObject manifest = new JSONObject();
            manifest.put("format", FORMAT);
            manifest.put("version", FORMAT_VERSION);
            manifest.put("plugins", list);
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(manifest.toString(2).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        } catch (Throwable t) {
            FileLog.e("PluginsBackup: export failed", t);
            //noinspection ResultOfMethodCallIgnored
            out.delete();
            return null;
        } finally {
            PluginArchiveHelper.deleteRecursive(tempDir);
        }
        return out;
    }

    private static boolean isEnabled(PluginsController controller, Plugin plugin) {
        if (controller.preferences != null) {
            return controller.preferences.getBoolean(
                    PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + plugin.getId(),
                    plugin.isEnabled());
        }
        return plugin.isEnabled();
    }

    /** Installed payload of a plugin: directory first, then .dex, then legacy .py. */
    private static Payload findPayload(File pluginsDir, String id) {
        File dir = new File(pluginsDir, id);
        if (dir.isDirectory()
                && (PythonPluginsEngine.isPluginDirectory(dir) || DexPluginsEngine.resolveDexFile(dir) != null)) {
            return new Payload(null, dir, EXT_ELYX);
        }
        File dex = new File(pluginsDir, id + EXT_DEX);
        if (dex.isFile()) {
            return new Payload(dex, null, EXT_DEX);
        }
        File py = new File(pluginsDir, id + EXT_PY);
        if (py.isFile()) {
            return new Payload(py, null, EXT_PY);
        }
        return null;
    }

    private static void addPayload(ZipOutputStream zip, Payload payload, String entryName, File tempDir) throws IOException {
        File source = payload.file;
        if (payload.dir != null) {
            source = new File(tempDir, payload.dir.getName() + EXT_ELYX);
            if (!PluginArchiveHelper.zipTree(payload.dir, source)) {
                throw new IOException("Cannot pack plugin directory " + payload.dir);
            }
        }
        if (source == null || !source.isFile()) {
            throw new IOException("Plugin payload is missing");
        }
        if (source.length() > MAX_PAYLOAD_SIZE) {
            throw new IOException("Plugin payload is too large: " + source.getName());
        }
        zip.putNextEntry(new ZipEntry(entryName));
        try (InputStream in = new FileInputStream(source)) {
            copy(in, zip, MAX_PAYLOAD_SIZE);
        }
        zip.closeEntry();
        if (payload.dir != null) {
            //noinspection ResultOfMethodCallIgnored
            source.delete();
        }
    }

    private static JSONObject readSettings(String id) {
        JSONObject result = new JSONObject();
        Map<String, ?> settings = null;
        try {
            settings = PythonPluginsEngine.INSTANCE.getAllPluginSettings(id);
        } catch (Throwable t) {
            FileLog.e("PluginsBackup: cannot read settings of " + id, t);
        }
        if (settings != null) {
            for (Map.Entry<String, ?> entry : settings.entrySet()) {
                putJson(result, entry.getKey(), entry.getValue());
            }
            return result;
        }
        // The Python engine may not be initialized; the settings file is still on disk.
        File file = new File(new File(PluginsController.getInstance().pluginsDir, id), "settings.json");
        if (file.isFile()) {
            try {
                JSONObject stored = new JSONObject(readText(file, MAX_MANIFEST_SIZE));
                Iterator<String> keys = stored.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    result.put(key, stored.opt(key));
                }
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: cannot read settings file of " + id, t);
            }
        }
        return result;
    }

    private static JSONObject readLegacySettings(String id) {
        JSONObject result = new JSONObject();
        try {
            Map<String, Object> legacy = PythonPluginsEngine.INSTANCE.readLegacySettings(id);
            for (Map.Entry<String, Object> entry : legacy.entrySet()) {
                putJson(result, entry.getKey(), entry.getValue());
            }
        } catch (Throwable t) {
            FileLog.e("PluginsBackup: cannot read legacy settings of " + id, t);
        }
        return result;
    }

    private static void putJson(JSONObject target, String key, Object value) {
        if (target == null || key == null) {
            return;
        }
        try {
            target.put(key, toJsonValue(value));
        } catch (Throwable t) {
            FileLog.e("PluginsBackup: cannot serialize setting " + key, t);
        }
    }

    private static Object toJsonValue(Object value) {
        if (value == null) {
            return JSONObject.NULL;
        }
        if (value instanceof Boolean || value instanceof Number || value instanceof String
                || value instanceof JSONObject || value instanceof JSONArray) {
            return value;
        }
        if (value instanceof Map) {
            JSONObject object = new JSONObject();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                putJson(object, String.valueOf(entry.getKey()), entry.getValue());
            }
            return object;
        }
        if (value instanceof Collection) {
            JSONArray array = new JSONArray();
            for (Object item : (Collection<?>) value) {
                array.put(toJsonValue(item));
            }
            return array;
        }
        if (value instanceof Object[]) {
            JSONArray array = new JSONArray();
            for (Object item : (Object[]) value) {
                array.put(toJsonValue(item));
            }
            return array;
        }
        return String.valueOf(value);
    }

    // ---------------------------------------------------------------------------------
    // Import
    // ---------------------------------------------------------------------------------

    /**
     * Restores plugins from an archive produced by {@link #export()}. Safe to call from any
     * thread; the work is queued on the plugins queue and the callback is invoked without
     * touching the UI.
     */
    public static void importAll(File archive, ImportCallback callback) {
        if (archive == null || !archive.isFile()) {
            notifyDone(callback, 0, 0);
            return;
        }
        try {
            PluginsController.runOnPluginsQueue(() -> {
            int imported = 0;
            int total = 0;
            File tempDir = null;
            try {
                File cacheDir = AndroidUtilities.getCacheDir();
                if (cacheDir == null) {
                    return;
                }
                tempDir = new File(cacheDir, "plugins_import_" + System.currentTimeMillis());
                try (InputStream in = new FileInputStream(archive)) {
                    if (!PluginArchiveHelper.extractSafely(in, tempDir)) {
                        return;
                    }
                }
                File manifestFile = new File(tempDir, MANIFEST);
                if (!manifestFile.isFile()) {
                    return;
                }
                JSONObject manifest = new JSONObject(readText(manifestFile, MAX_MANIFEST_SIZE));
                if (!FORMAT.equals(manifest.optString("format"))
                        || manifest.optInt("version", 0) != FORMAT_VERSION) {
                    return;
                }
                JSONArray list = manifest.optJSONArray("plugins");
                if (list == null) {
                    return;
                }

                List<Entry> entries = validateEntries(tempDir, list);
                total = entries.size();
                PluginsController controller = PluginsController.getInstance();
                for (Entry entry : entries) {
                    try {
                        if (importEntry(controller, tempDir, entry)) {
                            imported++;
                        }
                    } catch (Throwable t) {
                        FileLog.e("PluginsBackup: cannot restore " + entry.id, t);
                    }
                }
                controller.notifyPluginsChanged();
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: import failed", t);
            } finally {
                PluginArchiveHelper.deleteRecursive(tempDir);
                notifyDone(callback, imported, total);
            }
            });
        } catch (Throwable t) {
            FileLog.e("PluginsBackup: cannot queue import", t);
            notifyDone(callback, 0, 0);
        }
    }

    private static void notifyDone(ImportCallback callback, int imported, int total) {
        if (callback == null) {
            return;
        }
        try {
            callback.onDone(imported, total);
        } catch (Throwable t) {
            FileLog.e("PluginsBackup: import callback failed", t);
        }
    }

    /** Validates ids and entry names before anything is replaced. */
    private static List<Entry> validateEntries(File tempDir, JSONArray list) {
        List<Entry> entries = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        Set<String> files = new HashSet<>();
        int length = Math.min(list.length(), MAX_PLUGINS);
        for (int i = 0; i < length; i++) {
            JSONObject item = list.optJSONObject(i);
            if (item == null) {
                continue;
            }
            String id = stringOrNull(item, "id");
            String file = stringOrNull(item, "file");
            if (!isSafeId(id) || !ids.add(id)) {
                continue;
            }
            String extension = extensionOf(file);
            if (extension == null || !file.equals("plugins/" + id + extension) || !files.add(file)) {
                continue;
            }
            File payload = new File(tempDir, file);
            if (!payload.isFile() || !isWithin(tempDir, payload)) {
                continue;
            }
            if (EXT_DEX.equals(extension) && !DexPluginsEngine.isDexPayload(payload)) {
                continue;
            }
            if (EXT_PY.equals(extension)
                    && (payload.length() == 0 || DexPluginsEngine.isDexPayload(payload)
                    || PluginArchiveHelper.isZip(payload))) {
                continue;
            }
            entries.add(new Entry(id, extension, payload, item));
        }
        return entries;
    }

    /** Replaces one plugin payload, keeping/restoring its settings and grants. */
    private static boolean importEntry(PluginsController controller, File tempDir, Entry entry) {
        File pluginsDir = controller.pluginsDir;
        if (pluginsDir == null) {
            return false;
        }
        String id = entry.id;
        File sourceDir = null;
        File sourceFile = null;
        boolean directoryPayload = EXT_ELYX.equals(entry.extension) || EXT_EAF.equals(entry.extension);
        if (directoryPayload) {
            File staging = new File(tempDir, "unpack_" + id);
            PluginArchiveHelper.Unpacked unpacked = PluginArchiveHelper.unpackArchive(entry.payload, staging);
            if (unpacked == null || !unpacked.isValid()) {
                PluginArchiveHelper.deleteRecursive(staging);
                return false;
            }
            sourceDir = unpacked.dir;
            pruneRuntimeFiles(sourceDir, true);
        } else {
            sourceFile = entry.payload;
        }

        boolean pythonPayload = sourceDir != null
                ? PythonPluginsEngine.isPluginDirectory(sourceDir)
                : EXT_PY.equals(entry.extension);
        if (!pythonPayload && sourceDir != null && DexPluginsEngine.resolveDexFile(sourceDir) == null) {
            return false;
        }
        if (!pythonPayload && sourceFile != null && !DexPluginsEngine.isDexPayload(sourceFile)) {
            return false;
        }
        // Validate the payload before the installed copy is touched.
        Plugin preparedMetadata = null;
        Map<String, String> preparedDexMetadata = null;
        if (pythonPayload) {
            File source = sourceDir != null ? sourceDir : sourceFile;
            PluginsController.PluginValidationResult validation =
                    PythonPluginsEngine.INSTANCE.validatePlugin(source);
            if (validation != null && validation.plugin != null) {
                if (!id.equals(validation.plugin.getId())) {
                    FileLog.e("PluginsBackup: plugin id mismatch for " + id + ": "
                            + validation.plugin.getId());
                    return false;
                }
                preparedMetadata = validation.plugin;
            }
        } else {
            File source = sourceDir != null ? sourceDir : sourceFile;
            try {
                preparedDexMetadata = DexPluginsEngine.INSTANCE.parsePluginMetadata(
                        source != null ? source.getAbsolutePath() : null);
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: cannot read DEX metadata of " + id, t);
            }
        }
        boolean validated = preparedMetadata != null
                || (preparedDexMetadata != null && !preparedDexMetadata.isEmpty());

        Plugin existing = controller.plugins.get(id);
        String enabledKey = PluginsController.PREF_PLUGIN_ENABLED_KEY_PREFIX + id;
        boolean wasEnabled = existing != null && existing.isEnabled();
        if (existing != null && controller.preferences != null) {
            wasEnabled = controller.preferences.getBoolean(enabledKey, wasEnabled);
        }

        PluginsController.PluginsEngine oldEngine = controller.getPluginEngine(id);
        if (oldEngine != null) {
            try {
                oldEngine.setPluginEnabled(id, false, null);
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: cannot unload " + id, t);
            }
        }

        // The settings file lives in plugins/<id>/ even for .py plugins; keep it safe
        // while the payload directory is replaced.
        File settingsFile = new File(new File(pluginsDir, id), "settings.json");
        File settingsBackup = null;
        if (settingsFile.isFile()) {
            settingsBackup = new File(tempDir, "settings_" + id + ".json");
            if (!PluginArchiveHelper.copyTree(settingsFile, settingsBackup)) {
                settingsBackup = null;
            }
        }

        // Move the old payload aside instead of deleting it outright, so an IO failure
        // while copying the restored payload can be rolled back.
        File targetDir = new File(pluginsDir, id);
        File targetFile = sourceDir == null ? new File(pluginsDir, id + entry.extension) : null;
        File oldDirBackup = new File(pluginsDir, "." + id + ".restore.old");
        File oldPyBackup = new File(pluginsDir, "." + id + ".restore.old.py");
        File oldDexBackup = new File(pluginsDir, "." + id + ".restore.old.dex");
        PluginArchiveHelper.deleteRecursive(oldDirBackup);
        //noinspection ResultOfMethodCallIgnored
        oldPyBackup.delete();
        //noinspection ResultOfMethodCallIgnored
        oldDexBackup.delete();
        boolean hadOldDir = targetDir.exists();
        if (hadOldDir && !targetDir.renameTo(oldDirBackup)) {
            restoreSettingsFile(settingsBackup, settingsFile);
            return false;
        }
        File oldPy = new File(pluginsDir, id + ".py");
        boolean hadOldPy = oldPy.isFile();
        if (hadOldPy && !oldPy.renameTo(oldPyBackup)) {
            if (hadOldDir) {
                //noinspection ResultOfMethodCallIgnored
                oldDirBackup.renameTo(targetDir);
            }
            restoreSettingsFile(settingsBackup, settingsFile);
            return false;
        }
        File oldDex = new File(pluginsDir, id + ".dex");
        boolean hadOldDex = oldDex.isFile();
        if (hadOldDex && !oldDex.renameTo(oldDexBackup)) {
            if (hadOldPy) {
                //noinspection ResultOfMethodCallIgnored
                oldPyBackup.renameTo(oldPy);
            }
            if (hadOldDir) {
                //noinspection ResultOfMethodCallIgnored
                oldDirBackup.renameTo(targetDir);
            }
            restoreSettingsFile(settingsBackup, settingsFile);
            return false;
        }
        for (String extension : new String[]{EXT_ELYX, EXT_EAF}) {
            File oldArchive = new File(pluginsDir, id + extension);
            if (oldArchive.exists()) {
                //noinspection ResultOfMethodCallIgnored
                oldArchive.delete();
            }
        }

        boolean copied;
        if (sourceDir != null) {
            copied = PluginArchiveHelper.copyTree(sourceDir, targetDir);
        } else {
            copied = sourceFile != null && PluginArchiveHelper.copyTree(sourceFile, targetFile);
        }
        if (!copied) {
            PluginArchiveHelper.deleteRecursive(targetDir);
            if (targetFile != null) {
                //noinspection ResultOfMethodCallIgnored
                targetFile.delete();
            }
            if (hadOldDir) {
                //noinspection ResultOfMethodCallIgnored
                oldDirBackup.renameTo(targetDir);
            }
            if (hadOldPy) {
                //noinspection ResultOfMethodCallIgnored
                oldPyBackup.renameTo(oldPy);
            }
            if (hadOldDex) {
                //noinspection ResultOfMethodCallIgnored
                oldDexBackup.renameTo(oldDex);
            }
            restoreSettingsFile(settingsBackup, settingsFile);
            return false;
        }
        PluginArchiveHelper.deleteRecursive(oldDirBackup);
        //noinspection ResultOfMethodCallIgnored
        oldPyBackup.delete();
        //noinspection ResultOfMethodCallIgnored
        oldDexBackup.delete();

        PluginsController.PluginsEngine engine;
        Plugin metadata;
        if (pythonPayload) {
            engine = PythonPluginsEngine.INSTANCE;
            metadata = preparedMetadata;
            if (metadata == null) {
                metadata = existing != null ? existing : new Plugin(id, pluginName(entry.item, id));
            }
            metadata.setEngine(PluginsConstants.PYTHON);
        } else {
            engine = DexPluginsEngine.INSTANCE;
            metadata = existing != null ? existing : new Plugin(id, pluginName(entry.item, id));
            if (preparedDexMetadata != null) {
                if (preparedDexMetadata.get("name") != null) {
                    metadata.setName(preparedDexMetadata.get("name"));
                }
                if (preparedDexMetadata.get("version") != null) {
                    metadata.setVersion(preparedDexMetadata.get("version"));
                }
                if (preparedDexMetadata.get("author") != null) {
                    metadata.setAuthor(preparedDexMetadata.get("author"));
                }
                if (preparedDexMetadata.get("description") != null) {
                    metadata.setDescription(preparedDexMetadata.get("description"));
                }
            }
            metadata.setEngine(PluginsConstants.DEX);
        }
        if (!validated) {
            String version = stringOrNull(entry.item, "version");
            if (version != null && !version.isEmpty()) {
                metadata.setVersion(version);
            }
        }
        metadata.setCachedEngine(engine);
        metadata.setEnabled(false);
        controller.plugins.put(id, metadata);

        restoreSettings(engine, entry.item, id, settingsBackup, settingsFile);
        restoreLegacySettings(entry.item, id);
        restoreGrants(entry.item, id);

        boolean manifestEnabled = entry.item.optBoolean("enabled", wasEnabled);
        boolean enable = wasEnabled || manifestEnabled;
        if (controller.preferences != null) {
            controller.preferences.edit().putBoolean(enabledKey, enable).apply();
        }
        if (enable && !ExteraConfig.pluginsSafeMode && (existing != null || validated)) {
            try {
                engine.setPluginEnabled(id, true, null);
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: cannot reload " + id, t);
            }
        }
        return true;
    }

    private static void restoreSettings(PluginsController.PluginsEngine engine, JSONObject item, String id,
                                        File settingsBackup, File settingsFile) {
        JSONObject settings = objectOrNull(item, "settings");
        if (settings == null) {
            restoreSettingsFile(settingsBackup, settingsFile);
            return;
        }
        try {
            engine.clearPluginSettings(id);
        } catch (Throwable t) {
            FileLog.e("PluginsBackup: cannot clear settings of " + id, t);
        }
        Iterator<String> keys = settings.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = toJavaValue(settings.opt(key));
            if (value == null) {
                continue;
            }
            try {
                engine.setPluginSetting(id, key, value);
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: cannot restore setting " + id + "/" + key, t);
            }
        }
        // The Python engine caches settings in memory; write the exact JSON too so a
        // not-yet-initialized engine still sees them after the next start.
        if (engine == PythonPluginsEngine.INSTANCE) {
            writeJson(settingsFile, settings);
        }
    }

    private static void restoreSettingsFile(File backup, File target) {
        if (backup == null || !backup.isFile() || target == null) {
            return;
        }
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return;
        }
        if (!PluginArchiveHelper.copyTree(backup, target)) {
            FileLog.e("PluginsBackup: cannot restore settings file " + target);
        }
    }

    private static void restoreLegacySettings(JSONObject item, String id) {
        JSONObject legacy = objectOrNull(item, "legacySettings");
        if (legacy == null || ApplicationLoader.applicationContext == null) {
            return;
        }
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences(
                PluginsConstants.SETTINGS_PREFS_PREFIX + id, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = preferences.edit().clear();
        Iterator<String> keys = legacy.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            putLegacy(editor, key, legacy.opt(key));
        }
        editor.apply();
    }

    private static void restoreGrants(JSONObject item, String id) {
        // setLevel() may trim the stored grants; keep the current ones to put them back
        // when the manifest carries no grant record.
        List<String> preserved = PluginPermissions.getStored(id);
        if (item.has("level") && !item.isNull("level")) {
            try {
                PluginTrustLevel.setLevel(id, item.optInt("level", PluginTrustLevel.DEFAULT));
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: cannot restore trust level of " + id, t);
            }
        }
        JSONArray permissions = arrayOrNull(item, "permissions");
        if (permissions != null) {
            List<String> values = new ArrayList<>();
            for (int i = 0; i < permissions.length(); i++) {
                Object permission = permissions.opt(i);
                if (permission instanceof String) {
                    values.add((String) permission);
                }
            }
            try {
                PluginPermissions.setGranted(id, values);
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: cannot restore permissions of " + id, t);
            }
        } else if (preserved != null) {
            try {
                PluginPermissions.setGranted(id, preserved);
            } catch (Throwable t) {
                FileLog.e("PluginsBackup: cannot preserve permissions of " + id, t);
            }
        }
    }

    private static Object toJavaValue(Object value) {
        if (value == null || value == JSONObject.NULL) {
            return null;
        }
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            Map<String, Object> map = new LinkedHashMap<>();
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                Object converted = toJavaValue(object.opt(key));
                if (converted != null) {
                    map.put(key, converted);
                }
            }
            return map;
        }
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            List<Object> list = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                Object converted = toJavaValue(array.opt(i));
                if (converted != null) {
                    list.add(converted);
                }
            }
            return list;
        }
        return value;
    }

    private static void putLegacy(SharedPreferences.Editor editor, String key, Object value) {
        if (editor == null || key == null || value == null || value == JSONObject.NULL) {
            return;
        }
        if (value instanceof Boolean) {
            editor.putBoolean(key, (Boolean) value);
        } else if (value instanceof Integer) {
            editor.putInt(key, (Integer) value);
        } else if (value instanceof Long) {
            editor.putLong(key, (Long) value);
        } else if (value instanceof Float) {
            editor.putFloat(key, (Float) value);
        } else if (value instanceof Double) {
            editor.putFloat(key, ((Double) value).floatValue());
        } else if (value instanceof String) {
            editor.putString(key, (String) value);
        } else if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            Set<String> strings = new LinkedHashSet<>();
            boolean allStrings = true;
            for (int i = 0; i < array.length(); i++) {
                Object item = array.opt(i);
                if (item instanceof String) {
                    strings.add((String) item);
                } else {
                    allStrings = false;
                    break;
                }
            }
            if (allStrings) {
                editor.putStringSet(key, strings);
            } else {
                editor.putString(key, array.toString());
            }
        } else {
            editor.putString(key, value.toString());
        }
    }

    // ---------------------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------------------

    private static boolean isSafeId(String id) {
        if (id == null || id.isEmpty() || id.length() > 64) {
            return false;
        }
        if (id.equals(".") || id.equals("..") || id.startsWith(".")) {
            return false;
        }
        for (int i = 0; i < id.length(); i++) {
            char ch = id.charAt(i);
            boolean valid = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9') || ch == '_' || ch == '-' || ch == '.';
            if (!valid) {
                return false;
            }
        }
        return true;
    }

    private static String extensionOf(String name) {
        if (name == null) {
            return null;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String extension : PAYLOAD_EXTENSIONS) {
            if (lower.endsWith(extension)) {
                return extension;
            }
        }
        return null;
    }

    private static boolean isWithin(File base, File target) {
        try {
            String root = base.getCanonicalPath() + File.separator;
            return target.getCanonicalPath().startsWith(root);
        } catch (IOException e) {
            return false;
        }
    }

    private static String stringOrNull(JSONObject item, String key) {
        Object value = item != null ? item.opt(key) : null;
        return value instanceof String ? (String) value : null;
    }

    private static String pluginName(JSONObject item, String id) {
        String name = stringOrNull(item, "name");
        return name != null && !name.isEmpty() ? name : id;
    }

    private static JSONObject objectOrNull(JSONObject item, String key) {
        if (item == null || !item.has(key) || item.isNull(key)) {
            return null;
        }
        return item.optJSONObject(key);
    }

    private static JSONArray arrayOrNull(JSONObject item, String key) {
        if (item == null || !item.has(key) || item.isNull(key)) {
            return null;
        }
        return item.optJSONArray(key);
    }

    /** Drops runtime state from an unpacked payload before it is installed. */
    private static void pruneRuntimeFiles(File dir, boolean top) {
        File[] children = dir != null ? dir.listFiles() : null;
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                if ("__pycache__".equals(child.getName())) {
                    PluginArchiveHelper.deleteRecursive(child);
                } else {
                    pruneRuntimeFiles(child, false);
                }
            } else if (top && "settings.json".equals(child.getName())) {
                //noinspection ResultOfMethodCallIgnored
                child.delete();
            }
        }
    }

    private static String readText(File file, long limit) throws IOException {
        if (file == null || !file.isFile()) {
            throw new IOException("File not found");
        }
        if (file.length() > limit) {
            throw new IOException("File is too large: " + file.getName());
        }
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            copy(in, out, limit);
            return out.toString("UTF-8");
        }
    }

    private static void writeJson(File file, JSONObject json) {
        if (file == null || json == null) {
            return;
        }
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return;
        }
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(json.toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (Throwable t) {
            FileLog.e("PluginsBackup: cannot write settings file " + file, t);
        }
    }

    private static void copy(InputStream in, OutputStream out, long limit) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > limit) {
                throw new IOException("Entry is too large");
            }
            out.write(buffer, 0, read);
        }
    }

    private static final class Payload {
        final File file;
        final File dir;
        final String extension;

        Payload(File file, File dir, String extension) {
            this.file = file;
            this.dir = dir;
            this.extension = extension;
        }
    }

    private static final class Entry {
        final String id;
        final String extension;
        final File payload;
        final JSONObject item;

        Entry(String id, String extension, File payload, JSONObject item) {
            this.id = id;
            this.extension = extension;
            this.payload = payload;
            this.item = item;
        }
    }
}
