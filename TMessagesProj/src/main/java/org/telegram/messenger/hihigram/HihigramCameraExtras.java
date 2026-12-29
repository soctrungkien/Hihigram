package org.telegram.messenger.hihigram;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Camera 2.0 preferences stored in the shared Hihigram config. The existing
 * exteraGram camera engine options (lens facing, stabilization, mirroring,
 * wide-angle start, seamless switching) keep living in their own settings.
 */
public final class HihigramCameraExtras {
    public static final String FLASH_MODE_AUTO = "auto";
    public static final String FLASH_MODE_ON = "on";
    public static final String FLASH_MODE_OFF = "off";
    public static final String[] FLASH_MODES = {FLASH_MODE_AUTO, FLASH_MODE_ON, FLASH_MODE_OFF};

    private HihigramCameraExtras() {
    }

    public static boolean preferOriginal() {
        return preferOriginalQuality();
    }

    public static boolean preferOriginalQuality() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.CAMERA_PREFER_ORIGINAL, false);
    }

    public static boolean hideCameraTile() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.CAMERA_HIDE_TILE, false);
    }

    public static boolean systemPhotoPicker() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.CAMERA_SYSTEM_PHOTO_PICKER, false);
    }

    public static boolean cameraInVideoMessages() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.CAMERA_IN_VIDEO_MESSAGES, false);
    }

    public static boolean gridEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.CAMERA_GRID_ENABLED, false);
    }

    /** One of {@link #FLASH_MODE_AUTO}, {@link #FLASH_MODE_ON} or {@link #FLASH_MODE_OFF}. */
    public static String flashMode() {
        return preferredFlashMode(FLASH_MODE_AUTO);
    }

    public static String preferredFlashMode(String defaultValue) {
        String fallback = normalizeFlashMode(defaultValue);
        try {
            String value = HihigramPrefs.getString(HihigramFeatureKeys.CAMERA_FLASH_MODE, fallback);
            return normalizeFlashMode(value);
        } catch (ClassCastException ignored) {
            return fallback;
        }
    }

    public static boolean isFlashEnabledByDefault() {
        return FLASH_MODE_ON.equals(flashMode());
    }

    public static boolean shouldUseSystemPhotoPicker() {
        return systemPhotoPicker();
    }

    /** Ask capture code to keep the highest available quality instead of downscaling. */
    public static boolean originalQualityBoost() {
        return preferOriginal();
    }

    private static String normalizeFlashMode(String value) {
        if (FLASH_MODE_ON.equals(value)) {
            return FLASH_MODE_ON;
        }
        if (FLASH_MODE_OFF.equals(value)) {
            return FLASH_MODE_OFF;
        }
        return FLASH_MODE_AUTO;
    }
}
