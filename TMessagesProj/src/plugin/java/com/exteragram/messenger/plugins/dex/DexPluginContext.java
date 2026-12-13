package com.exteragram.messenger.plugins.dex;

import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.utils.ClassProxy;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Bridge between a DEX plugin and the host: class resolution through the plugin's
 * {@link dalvik.system.DexClassLoader}, Xposed hooks registered in the controller
 * (so {@link com.exteragram.messenger.plugins.hooks.XposedHookRecord} owns their cleanup),
 * proxy generation through {@link ClassProxy} and access to the plugin's own settings/files.
 */
public final class DexPluginContext {

    private final String pluginId;
    private final File pluginDir;
    private final ClassLoader classLoader;

    DexPluginContext(String pluginId, File pluginDir, ClassLoader classLoader) {
        this.pluginId = pluginId;
        this.pluginDir = pluginDir;
        this.classLoader = classLoader;
    }

    public String getPluginId() {
        return pluginId;
    }

    public File getPluginDir() {
        return pluginDir;
    }

    public File getAssetsDir() {
        return pluginDir != null ? new File(pluginDir, "assets") : null;
    }

    public ClassLoader getClassLoader() {
        return classLoader;
    }

    public Class<?> findClass(String name) throws ClassNotFoundException {
        return app.exteraless.plugins.ClassAliases.findClass(name, classLoader);
    }

    // ---- hooks ---------------------------------------------------------------

    public XC_MethodHook.Unhook hookMethod(Member method, XC_MethodHook callback) {
        if (!checkHooksPermission("hookMethod")) {
            return null;
        }
        XC_MethodHook.Unhook unhook = XposedBridge.hookMethod(method, callback);
        PluginsController.getInstance().addXposedHook(pluginId, unhook);
        return unhook;
    }

    public List<XC_MethodHook.Unhook> hookAllMethods(Class<?> clazz, String methodName, XC_MethodHook callback) {
        List<XC_MethodHook.Unhook> result = new ArrayList<>();
        if (clazz == null || !checkHooksPermission("hookAllMethods")) {
            return result;
        }
        Set<XC_MethodHook.Unhook> unhooks = XposedBridge.hookAllMethods(clazz, methodName, callback);
        for (XC_MethodHook.Unhook unhook : unhooks) {
            PluginsController.getInstance().addXposedHook(pluginId, unhook);
            result.add(unhook);
        }
        return result;
    }

    public List<XC_MethodHook.Unhook> hookAllMethods(String className, String methodName, XC_MethodHook callback) {
        try {
            return hookAllMethods(findClass(className), methodName, callback);
        } catch (Throwable t) {
            FileLog.e("DEX plugin " + pluginId + ": class not found: " + className, t);
            return new ArrayList<>();
        }
    }

    public List<XC_MethodHook.Unhook> hookAllConstructors(Class<?> clazz, XC_MethodHook callback) {
        List<XC_MethodHook.Unhook> result = new ArrayList<>();
        if (clazz == null || !checkHooksPermission("hookAllConstructors")) {
            return result;
        }
        Set<XC_MethodHook.Unhook> unhooks = XposedBridge.hookAllConstructors(clazz, callback);
        for (XC_MethodHook.Unhook unhook : unhooks) {
            PluginsController.getInstance().addXposedHook(pluginId, unhook);
            result.add(unhook);
        }
        return result;
    }

    private boolean checkHooksPermission(String what) {
        return app.exteraless.plugins.PluginPermissions.check(pluginId,
                app.exteraless.plugins.PluginPermissions.HOOKS, what);
    }

    // ---- proxy / dex maker -----------------------------------------------------

    public Class<?> createProxyClass(Class<?> baseClass,
                                     Utilities.Callback3Return<Object, String, Object[], Object> callback,
                                     List<Method> methods,
                                     List<Constructor<?>> constructors) throws Exception {
        if (!checkHooksPermission("createProxyClass")) {
            throw new SecurityException("Missing hooks permission");
        }
        return ClassProxy.createProxyClassWithParent(classLoader, baseClass, callback,
                null, null, methods, constructors, null, null);
    }

    public Class<?> createProxyClass(Class<?> baseClass,
                                     Utilities.Callback3Return<Object, String, Object[], Object> callback,
                                     ClassProxy.DexMakerHook dexMakerHook,
                                     List<Class<?>> interfaces,
                                     List<Method> methods,
                                     List<Constructor<?>> constructors,
                                     List<ClassProxy.ProxyMethodSpec> methodSpecs,
                                     List<ClassProxy.FieldSpec> fieldSpecs) throws Exception {
        if (!checkHooksPermission("createProxyClass")) {
            throw new SecurityException("Missing hooks permission");
        }
        return ClassProxy.createProxyClassWithParent(classLoader, baseClass, callback, dexMakerHook,
                interfaces, methods, constructors, methodSpecs, fieldSpecs);
    }

    // ---- settings / files ------------------------------------------------------

    public Object getSetting(String key, Object defaultValue) {
        PluginsController.PluginsEngine engine = PluginsController.getInstance().getPluginEngine(pluginId);
        return engine != null ? engine.getPluginSetting(pluginId, key, defaultValue) : defaultValue;
    }

    public void setSetting(String key, Object value) {
        PluginsController.getInstance().setPluginSetting(pluginId, key, value);
    }

    public Map<String, ?> getAllSettings() {
        return PluginsController.getInstance().getPluginSettingsPreferences(pluginId);
    }

    public File resolveFile(String relativePath) {
        return pluginDir != null ? new File(pluginDir, relativePath) : null;
    }
}
