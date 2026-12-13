package com.exteragram.messenger.plugins.dex;

import java.util.Collections;
import java.util.List;

/**
 * Entry point of a compiled (.dex) Hihigram plugin.
 *
 * <p>A DEX plugin ships one class implementing this interface. The loader finds it by reading
 * the DEX class definitions (no class is initialized during discovery), instantiates it with the
 * no-argument constructor and calls {@link #onLoad(DexPluginContext)}. Everything the plugin
 * registers through the context (Xposed hooks, proxy classes) is tracked by plugin id and
 * removed when the plugin is disabled or deleted.</p>
 *
 * <p>Minimal example:</p>
 * <pre>
 * public final class MyPlugin implements DexPlugin {
 *     public String getId() { return "my_plugin"; }
 *     public void onLoad(DexPluginContext context) {
 *         context.hookAllMethods("org.telegram.ui.ChatActivity", "onFragmentCreate", hook);
 *     }
 * }
 * </pre>
 *
 * <p>Do not bundle this interface (or {@link DexPluginContext}) inside the plugin dex: the host
 * provides them through the parent class loader, and a second copy would make
 * {@code instanceof} checks fail.</p>
 */
public interface DexPlugin {

    /** Stable plugin id; must match the installed file name. */
    String getId();

    default String getName() {
        return getId();
    }

    default String getVersion() {
        return "1.0";
    }

    default String getAuthor() {
        return "unknown";
    }

    default String getDescription() {
        return "";
    }

    /**
     * Permissions the plugin needs, using the keys of
     * {@link app.exteraless.plugins.PluginPermissions}. The user sees them before installing.
     */
    default List<String> getPermissions() {
        return Collections.emptyList();
    }

    default List<String> getRequirements() {
        return Collections.emptyList();
    }

    /** Called once when the plugin is enabled. Throwing disables the plugin. */
    void onLoad(DexPluginContext context) throws Exception;

    /** Called before the hooks are removed. */
    default void onUnload() {
    }

    /** App lifecycle events (see {@code PluginsConstants.APP_*}). */
    default void onAppEvent(String event) {
    }
}
