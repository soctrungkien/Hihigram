package org.telegram.messenger.hihigram;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.Build;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;

/** Wraps androidx BiometricPrompt so callers can gate any screen with one call. */
public final class HihigramBiometricGate {
    private HihigramBiometricGate() {
    }

    /** True when biometrics or a secure device credential can be used on this device. */
    public static boolean isAvailable(Context context) {
        if (context == null || Build.VERSION.SDK_INT < 28) {
            return false;
        }
        try {
            if (BiometricManager.from(context)
                    .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    == BiometricManager.BIOMETRIC_SUCCESS) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        try {
            KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
            return keyguardManager != null && keyguardManager.isDeviceSecure();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Shows a system biometric/device-credential prompt. Returns true when a prompt
     * was actually started; if authentication is unavailable (API 27, no enrollment,
     * no secure lock screen) {@code onSuccess} runs immediately so a locked screen can
     * never become permanently unreachable.
     *
     * @return true if a prompt was launched; false if the fallback ran synchronously
     */
    public static boolean prompt(Activity activity, CharSequence title, CharSequence subtitle, Runnable onSuccess) {
        return prompt(activity, title, subtitle, onSuccess, null);
    }

    public static boolean prompt(Activity activity, CharSequence title, CharSequence subtitle,
                                 Runnable onSuccess, Runnable onCancel) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            if (onCancel != null) {
                onCancel.run();
            } else if (onSuccess != null) {
                onSuccess.run();
            }
            return false;
        }
        if (!isAvailable(activity)) {
            if (onSuccess != null) {
                onSuccess.run();
            }
            return false;
        }
        if (activity instanceof FragmentActivity) {
            try {
                return promptAndroidX((FragmentActivity) activity, title, subtitle, onSuccess, onCancel);
            } catch (Throwable t) {
                FileLog.e(t);
            }
        }
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                return promptPlatform(activity, title, subtitle, onSuccess, onCancel);
            } catch (Throwable t) {
                FileLog.e(t);
            }
        }
        if (onSuccess != null) {
            onSuccess.run();
        }
        return false;
    }

    private static boolean promptAndroidX(FragmentActivity activity, CharSequence title, CharSequence subtitle,
                                          Runnable onSuccess, Runnable onCancel) {
        BiometricPrompt prompt = new BiometricPrompt(activity,
                ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        if (onSuccess != null) {
                            onSuccess.run();
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        if (onCancel != null) {
                            onCancel.run();
                        }
                    }
                });
        BiometricPrompt.PromptInfo.Builder builder = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(title == null ? "" : title)
                .setSubtitle(subtitle == null ? "" : subtitle);
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG
                    | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        } else {
            builder.setDeviceCredentialAllowed(true);
        }
        prompt.authenticate(builder.build());
        return true;
    }

    private static boolean promptPlatform(Activity activity, CharSequence title, CharSequence subtitle,
                                           Runnable onSuccess, Runnable onCancel) {
        if (Build.VERSION.SDK_INT < 28) {
            return false;
        }
        final CancellationSignal cancellationSignal = new CancellationSignal();
        android.hardware.biometrics.BiometricPrompt.Builder builder =
                new android.hardware.biometrics.BiometricPrompt.Builder(activity)
                        .setTitle(title == null ? "" : title)
                        .setSubtitle(subtitle == null ? "" : subtitle);
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
                    | android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        } else {
            builder.setDeviceCredentialAllowed(true);
        }
        android.hardware.biometrics.BiometricPrompt platformPrompt = builder.build();
        platformPrompt.authenticate(cancellationSignal, activity.getMainExecutor(),
                new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult result) {
                        if (onSuccess != null) {
                            onSuccess.run();
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        if (onCancel != null) {
                            onCancel.run();
                        }
                    }
                });
        return true;
    }

    /** Backwards-compatible entry point used by existing callers. */
    public static void authenticate(Activity activity, CharSequence title, CharSequence subtitle, Runnable onSuccess) {
        prompt(activity, title, subtitle, onSuccess);
    }

    public static boolean shouldGateSettings() {
        return HihigramPrivacyCenter.biometricSettings();
    }

    public static boolean shouldGateArchive() {
        return HihigramPrivacyCenter.biometricArchive();
    }

    public static boolean shouldGateSecretChats() {
        return HihigramPrivacyCenter.biometricSecretChats();
    }

    public static boolean shouldGateCallsLog() {
        return HihigramPrivacyCenter.biometricCallsLog();
    }

    /**
     * Chat-level gate: locked chats always ask, archive folders follow the archive
     * toggle, secret chats follow the secret-chat toggle, and hidden chats stay
     * gated when the master biometric switch is enabled.
     */
    public static boolean shouldGateChat(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        if (HihigramPrivacyCenter.isLockedChat(account, dialogId)) {
            return true;
        }
        if (dialogId == DialogObject.makeFolderDialogId(1) || DialogObject.isFolderDialogId(dialogId)) {
            return HihigramPrivacyCenter.biometricArchive();
        }
        if (!HihigramPrivacyCenter.biometricEnabled()) {
            return false;
        }
        if (DialogObject.isEncryptedDialog(dialogId) && HihigramPrivacyCenter.biometricSecretChats()) {
            return true;
        }
        return HihigramPrivacyCenter.isHiddenChat(account, dialogId);
    }
}
