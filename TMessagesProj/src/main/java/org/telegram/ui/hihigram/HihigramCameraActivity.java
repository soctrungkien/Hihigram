package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramCameraExtras;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-9 Camera 2.0 settings. */
public class HihigramCameraActivity extends HihigramSettingsPageActivity {

    public HihigramCameraActivity() {
    }

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramCameraTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramCameraInfo));
        page.toggle(HihigramFeatureKeys.CAMERA_PREFER_ORIGINAL,
                LocaleController.getString(R.string.HihigramCameraPreferOriginal),
                LocaleController.getString(R.string.HihigramCameraPreferOriginalAbout), false);
        page.toggle(HihigramFeatureKeys.CAMERA_HIDE_TILE,
                LocaleController.getString(R.string.HihigramCameraHideTile),
                LocaleController.getString(R.string.HihigramCameraHideTileAbout), false);
        page.toggle(HihigramFeatureKeys.CAMERA_SYSTEM_PHOTO_PICKER,
                LocaleController.getString(R.string.HihigramCameraSystemPicker),
                LocaleController.getString(R.string.HihigramCameraSystemPickerAbout), false);
        page.toggle(HihigramFeatureKeys.CAMERA_IN_VIDEO_MESSAGES,
                LocaleController.getString(R.string.HihigramCameraInVideo),
                LocaleController.getString(R.string.HihigramCameraInVideoAbout), false);
        page.choice(HihigramFeatureKeys.CAMERA_FLASH_MODE,
                LocaleController.getString(R.string.HihigramCameraFlash),
                LocaleController.getString(R.string.HihigramCameraFlashAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramCameraFlashAuto),
                        LocaleController.getString(R.string.HihigramCameraFlashOn),
                        LocaleController.getString(R.string.HihigramCameraFlashOff)
                },
                HihigramCameraExtras.FLASH_MODES,
                HihigramCameraExtras.FLASH_MODE_AUTO);
        page.toggle(HihigramFeatureKeys.CAMERA_GRID_ENABLED,
                LocaleController.getString(R.string.HihigramCameraGrid),
                LocaleController.getString(R.string.HihigramCameraGridAbout), false);
        page.header(LocaleController.getString(R.string.HihigramCamera2Header));
        page.info(LocaleController.getString(R.string.HihigramCamera2Info));
        page.choice(HihigramFeatureKeys.CAMERA2_PRESET,
                LocaleController.getString(R.string.HihigramCamera2Preset),
                LocaleController.getString(R.string.HihigramCamera2PresetAbout),
                new String[]{
                        LocaleController.getString(R.string.HihigramCamera2PresetAuto),
                        LocaleController.getString(R.string.HihigramCamera2PresetQuality),
                        LocaleController.getString(R.string.HihigramCamera2PresetSpeed),
                        LocaleController.getString(R.string.HihigramCamera2PresetLowLight)
                },
                new String[]{"auto", "quality", "speed", "low_light"}, "auto");
        page.numeric(HihigramFeatureKeys.CAMERA2_ZOOM,
                LocaleController.getString(R.string.HihigramCamera2Zoom),
                LocaleController.getString(R.string.HihigramCamera2ZoomAbout), "1.0");
        page.toggle(HihigramFeatureKeys.CAMERA2_FALLBACK_SAFE,
                LocaleController.getString(R.string.HihigramCamera2FallbackSafe),
                LocaleController.getString(R.string.HihigramCamera2FallbackSafeAbout), true);
        page.toggle(HihigramFeatureKeys.CAMERA2_PRO_MODE,
                LocaleController.getString(R.string.HihigramCamera2ProMode),
                LocaleController.getString(R.string.HihigramCamera2ProModeAbout), false);
        page.toggle(HihigramFeatureKeys.CAMERA2_HDR,
                LocaleController.getString(R.string.HihigramCamera2Hdr),
                LocaleController.getString(R.string.HihigramCamera2HdrAbout), false);
        page.info(LocaleController.getString(R.string.HihigramCameraEngineInfo));
        page.info(LocaleController.getString(R.string.HihigramCameraNotice));
    }
}
