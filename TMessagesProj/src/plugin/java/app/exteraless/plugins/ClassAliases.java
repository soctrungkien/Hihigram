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
    }

    private ClassAliases() {
    }

    /** Returns the local class name for {@code name}, or {@code name} when there is no alias. */
    public static String resolve(String name) {
        if (name == null) {
            return null;
        }
        String target = EXACT.get(name);
        if (target == null || target.equals(name)) {
            return name;
        }
        try {
            Class.forName(target, false, ClassAliases.class.getClassLoader());
            return target;
        } catch (Throwable t) {
            return name;
        }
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
