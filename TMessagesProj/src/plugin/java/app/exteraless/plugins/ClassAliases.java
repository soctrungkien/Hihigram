package app.exteraless.plugins;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * exteraGram compatibility aliases: old class names plugins still import, mapped to the class
 * that actually exists in this build. Only aliases whose target resolves are applied, so the
 * table can be filled with names that may disappear in future refactors.
 */
public final class ClassAliases {

    private static final Map<String, String> EXACT = new LinkedHashMap<>();

    static {
        EXACT.put("com.exteragram.messenger.R", "org.telegram.messenger.R");
        EXACT.put("com.exteragram.messenger.utils.LocaleUtils", "com.exteragram.messenger.utils.text.LocaleUtils");
        EXACT.put("com.exteragram.messenger.utils.ChatUtils", "com.exteragram.messenger.utils.chats.ChatUtils");
        EXACT.put("com.exteragram.messenger.utils.SystemUtils", "com.exteragram.messenger.utils.system.SystemUtils");
        EXACT.put("com.exteragram.messenger.plugins.utils.ClassProxy", "com.exteragram.messenger.plugins.utils.ClassProxy");
        EXACT.put("com.exteragram.messenger.ai.AiConfig", "com.exteragram.messenger.ai.AiConfig");
        // exteraGram 12.9 class names used by catalog DEX plugins.
        EXACT.put("com.exteragram.messenger.preferences.MainPreferencesActivity", "tw.nekomimi.nekogram.settings.NekoSettingsActivity");
        EXACT.put("com.exteragram.messenger.pillstack.ui.PillStackLayout", "com.exteragram.messenger.pillstack.ui.PillStackView");
        EXACT.put("com.exteragram.messenger.plugins.utils.ClassProxy", "app.exteraless.plugins.utils.ClassProxyFactory");
    }

    /** Package prefixes tried in order when no exact alias exists. */
    private static final String[][] PREFIXES = {
            {"com.exteragram.messenger.preferences.", "tw.nekomimi.nekogram.settings."},
            {"com.exteragram.messenger.plugins.", "app.exteraless.plugins."},
            {"com.exteragram.messenger.feed.", "org.telegram.ui."},
            {"com.exteragram.messenger.", "org.telegram.messenger."}
    };

    private static ClassLoader classLoader() {
        return ClassAliases.class.getClassLoader();
    }

    private static boolean exists(String name) {
        if (name == null) {
            return false;
        }
        try {
            Class.forName(name, false, classLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private ClassAliases() {
    }

    /** Returns the local class name for {@code name}, or {@code name} when there is no alias. */
    /** Prevents recursion when a Class.forName hook calls back into resolve(). */
    private static final ThreadLocal<Boolean> RESOLVING = new ThreadLocal<>();

    public static String resolve(String name) {
        if (name == null || Boolean.TRUE.equals(RESOLVING.get())) {
            return name;
        }
        RESOLVING.set(Boolean.TRUE);
        try {
            return resolveInternal(name);
        } finally {
            RESOLVING.remove();
        }
    }

    private static String resolveInternal(String name) {
        String target = EXACT.get(name);
        if (target != null && exists(target)) {
            return target;
        }
        // Nested classes: resolve the outer class first, then re-attach the suffix.
        int dollar = name.lastIndexOf('$');
        if (dollar > 0) {
            String outer = resolve(name.substring(0, dollar));
            String nested = outer + name.substring(dollar);
            if (exists(nested)) {
                return nested;
            }
        }
        for (String[] prefix : PREFIXES) {
            if (name.startsWith(prefix[0])) {
                String candidate = prefix[1] + name.substring(prefix[0].length());
                if (exists(candidate)) {
                    return candidate;
                }
            }
        }
        return name;
    }

    /** Resolves and loads a class, following aliases. */
    public static Class<?> findClass(String name, ClassLoader loader) throws ClassNotFoundException {
        String resolved = resolve(name);
        try {
            return Class.forName(resolved, false, loader != null ? loader : ClassAliases.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            if (!resolved.equals(name)) {
                return Class.forName(name, false, loader);
            }
            throw e;
        }
    }
}
