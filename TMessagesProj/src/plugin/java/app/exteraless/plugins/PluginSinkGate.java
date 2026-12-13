package app.exteraless.plugins;

/**
 * Guards sensitive Java-side entry points against calls made from plugin code.
 *
 * <p>The plugin engine runs plugins in the same process, so a call cannot be told
 * apart from the app's own call without help from the engine. Until the engine
 * exposes the caller, nothing is refused and the methods stay available to the UI.
 */
public final class PluginSinkGate {

    private PluginSinkGate() {
    }

    /**
     * @param action short name of the guarded operation, for logging
     * @param quiet  when true, a refusal is not worth showing to the user
     * @return true when the call came from plugin code and must be refused
     */
    public static boolean refuseFromPlugin(String action, boolean quiet) {
        return false;
    }
}
