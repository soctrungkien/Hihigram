package app.exteraless.plugins;

import org.telegram.messenger.FileLog;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/**
 * Applies {@link ClassAliases} to reflective class lookups made by plugins.
 *
 * <p>Old catalog DEX plugins were compiled against exteraGram class names that no longer
 * exist in this fork. Rewriting the name at {@code Class.forName}/{@code loadClass} keeps
 * those plugins working without touching their bytecode. The bridge installs once and
 * silently stays off when the native hook runtime is unavailable.</p>
 */
public final class ClassResolutionBridge {

    private static volatile boolean installed;

    private ClassResolutionBridge() {
    }

    public static void install() {
        if (installed || !XposedBridge.isNativeAvailable()) {
            return;
        }
        synchronized (ClassResolutionBridge.class) {
            if (installed) {
                return;
            }
            try {
                XposedBridge.hookMethod(Class.class.getMethod("forName", String.class), new Rewriter(0));
                XposedBridge.hookMethod(ClassLoader.class.getMethod("loadClass", String.class), new Rewriter(0));
                installed = true;
            } catch (Throwable t) {
                FileLog.e("ClassResolutionBridge: cannot install alias hooks", t);
            }
        }
    }

    private static final class Rewriter extends XC_MethodHook {
        private final int argument;

        Rewriter(int argument) {
            this.argument = argument;
        }

        @Override
        protected void beforeHookedMethod(MethodHookParam param) {
            try {
                Object[] args = param.args;
                if (args == null || args.length <= argument || !(args[argument] instanceof String)) {
                    return;
                }
                String name = (String) args[argument];
                String resolved = ClassAliases.resolve(name);
                if (resolved != null && !resolved.equals(name)) {
                    args[argument] = resolved;
                }
            } catch (Throwable ignored) {
                // Never break the app's own class loading because of an alias table.
            }
        }
    }
}
