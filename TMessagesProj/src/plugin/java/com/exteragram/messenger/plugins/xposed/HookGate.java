package com.exteragram.messenger.plugins.xposed;

import app.exteraless.plugins.PluginPermissions;
import app.exteraless.plugins.PluginTrustLevel;

import java.lang.reflect.Member;

/**
 * Single gate for every plugin Xposed hook.
 *
 * <p>A hook may be installed or invoked only when all of the following hold:
 * <ul>
 *   <li>unsafe mode is on, or</li>
 *   <li>the plugin's trust level is {@link PluginTrustLevel#TRUSTED}, and</li>
 *   <li>{@link PluginPermissions#check(String, String, String)} grants {@code hooks}.</li>
 * </ul>
 *
 * <p>The permission check is always run so denials reach the audit journal and the
 * "permission missing" notice even when the trust level alone would already deny.
 * The gate deliberately depends only on the public permission/trust API, never on
 * {@code app.exteraless.plugins.xposed}.
 */
public final class HookGate {

    private HookGate() {
    }

    /** Outcome of a gate check: a boolean and a human-readable reason. */
    public static final class Result {

        private final boolean allowed;
        private final String reason;
        private final int trustLevel;
        private final boolean unsafeMode;

        private Result(boolean allowed, String reason, int trustLevel, boolean unsafeMode) {
            this.allowed = allowed;
            this.reason = reason;
            this.trustLevel = trustLevel;
            this.unsafeMode = unsafeMode;
        }

        public boolean isAllowed() {
            return allowed;
        }

        public String getReason() {
            return reason;
        }

        public int getTrustLevel() {
            return trustLevel;
        }

        public boolean isUnsafeMode() {
            return unsafeMode;
        }

        @Override
        public String toString() {
            return (allowed ? "allow" : "deny") + ": " + reason;
        }
    }

    public static Result check(String pluginId) {
        return check(pluginId, (String) null);
    }

    /**
     * @param what short description of the hook, e.g. {@code MessagesController.loadMessages}
     */
    public static Result check(String pluginId, String what) {
        if (pluginId == null || pluginId.isEmpty()) {
            return new Result(false, "unknown plugin", PluginTrustLevel.DEFAULT, false);
        }
        if (!app.exteraless.plugins.HookRecovery.hooksAllowed()) {
            return new Result(false, "native hooks disabled after repeated failures", PluginTrustLevel.DEFAULT, false);
        }
        final boolean unsafe = PluginPermissions.isUnsafeMode();
        final int level = PluginTrustLevel.getLevel(pluginId);
        final String label = what == null || what.isEmpty() ? "java hook" : what;

        // Always consult the permission layer: it records the audit entry and the denial
        // notice (and returns true immediately in unsafe mode).
        final boolean granted = PluginPermissions.check(pluginId, PluginPermissions.HOOKS, label);

        if (unsafe) {
            return new Result(true, "unsafe mode", level, true);
        }
        if (level == PluginTrustLevel.ISOLATED) {
            return new Result(false, "plugin is isolated", level, false);
        }
        if (level == PluginTrustLevel.GATED) {
            return new Result(false, "hooks require the trusted level", level, false);
        }
        if (!granted) {
            return new Result(false, "hooks permission is not granted", level, false);
        }
        return new Result(true, "trusted plugin with hooks permission", level, false);
    }

    public static Result check(String pluginId, Member target) {
        return check(pluginId, HookNumbers.targetName(target));
    }

    public static boolean allows(String pluginId) {
        return check(pluginId).isAllowed();
    }

    public static boolean allows(String pluginId, String what) {
        return check(pluginId, what).isAllowed();
    }

    public static boolean allows(String pluginId, Member target) {
        return check(pluginId, target).isAllowed();
    }

    /** Reason for the decision, e.g. {@code trusted plugin with hooks permission}. */
    public static String reason(String pluginId, String what) {
        return check(pluginId, what).getReason();
    }

    /** Denial reason, or {@code null} when the hook is allowed. */
    public static String denyReason(String pluginId, String what) {
        final Result result = check(pluginId, what);
        return result.isAllowed() ? null : result.getReason();
    }

    public static String denyReason(String pluginId, Member target) {
        final Result result = check(pluginId, target);
        return result.isAllowed() ? null : result.getReason();
    }
}
