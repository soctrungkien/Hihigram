package app.exteraless.plugins;

import com.exteragram.messenger.plugins.Plugin;
import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;

import org.json.JSONObject;
import org.telegram.messenger.FileLog;

import java.util.Map;

/**
 * Narrow facade the Python SDK calls through Chaquopy
 * ({@code from app.exteraless.plugins import PythonBridge}).
 *
 * <p>Only strings, numbers and booleans cross the bridge; structured values are JSON text.
 * It keeps plugin code away from the controller internals while exposing the operations the
 * SDK needs: settings get/set/export/import, logging and hook registration.</p>
 */
public final class PythonBridge {

    private PythonBridge() {
    }

    private static PluginsController controller() {
        return PluginsController.getInstance();
    }

    // ---- settings ---------------------------------------------------------

    /** JSON value of a setting, or null when unset. */
    public static String getSetting(String pluginId, String key) {
        PluginsController.PluginsEngine engine = controller().getPluginEngine(pluginId);
        if (engine == null) {
            return null;
        }
        Object value = engine.getPluginSetting(pluginId, key, null);
        return value == null ? null : encode(value);
    }

    private static String encode(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Boolean || value instanceof Number) {
            return value.toString();
        }
        if (value instanceof String) {
            return JSONObject.quote((String) value);
        }
        return JSONObject.quote(value.toString());
    }

    public static void setSetting(String pluginId, String key, String jsonValue, boolean reloadSettings) {
        PluginsController.PluginsEngine engine = controller().getPluginEngine(pluginId);
        if (engine == null) {
            return;
        }
        engine.setPluginSetting(pluginId, key, parse(jsonValue));
        if (reloadSettings) {
            controller().loadPluginSettings(pluginId);
        }
    }

    public static String exportSettings(String pluginId) {
        PluginsController.PluginsEngine engine = controller().getPluginEngine(pluginId);
        if (engine == null) {
            return "{}";
        }
        Map<String, ?> values = engine.getAllPluginSettings(pluginId);
        JSONObject json = new JSONObject();
        if (values != null) {
            for (Map.Entry<String, ?> entry : values.entrySet()) {
                try {
                    json.put(entry.getKey(), entry.getValue() != null ? entry.getValue() : JSONObject.NULL);
                } catch (Throwable t) {
                    json.opt(entry.getKey());
                }
            }
        }
        return json.toString();
    }

    public static void importSettings(String pluginId, String json, boolean reloadSettings) {
        PluginsController.PluginsEngine engine = controller().getPluginEngine(pluginId);
        if (engine == null || json == null) {
            return;
        }
        try {
            JSONObject object = new JSONObject(json);
            java.util.Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                engine.setPluginSetting(pluginId, key, object.opt(key));
            }
            if (reloadSettings) {
                controller().loadPluginSettings(pluginId);
            }
        } catch (Throwable t) {
            FileLog.e("PythonBridge: invalid settings JSON for " + pluginId, t);
        }
    }

    public static void replaceSettings(String pluginId, String json) {
        PluginsController.PluginsEngine engine = controller().getPluginEngine(pluginId);
        if (engine == null) {
            return;
        }
        engine.clearPluginSettings(pluginId);
        importSettings(pluginId, json, true);
    }

    private static Object parse(String jsonValue) {
        if (jsonValue == null) {
            return null;
        }
        try {
            return new JSONObject("{\"v\":" + jsonValue + "}").opt("v");
        } catch (Throwable t) {
            return jsonValue;
        }
    }

    // ---- logging -----------------------------------------------------------

    public static void log(String pluginId, String message) {
        FileLog.d("[plugin:" + pluginId + "] " + message);
        PluginLog.append(pluginId, "I", message);
    }

    public static void logStream(String pluginId, String level, String message) {
        PluginLog.append(pluginId, level != null ? level : "I", message);
    }

    // ---- hooks ---------------------------------------------------------------

    public static void addRequestHook(String pluginId, String requestName, boolean matchSubstring, int priority) {
        controller().addEventHook(pluginId, requestName, matchSubstring, priority);
    }

    public static void addSendMessageHook(String pluginId, int priority) {
        controller().addEventHook(pluginId, PluginsConstants.SEND_MESSAGE_HOOK, false, priority);
    }

    public static void removeHook(String pluginId, String hookName) {
        controller().removeEventHook(pluginId, hookName);
    }

    public static boolean hasPermission(String pluginId, String permission) {
        return PluginPermissions.has(pluginId, permission);
    }

    public static String pluginPath(String pluginId) {
        return controller().getPluginPath(pluginId);
    }

    public static String pluginName(String pluginId) {
        Plugin plugin = controller().getPlugin(pluginId);
        return plugin != null ? plugin.getDisplayName() : pluginId;
    }
}
