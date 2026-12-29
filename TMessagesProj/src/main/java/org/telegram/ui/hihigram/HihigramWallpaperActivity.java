package org.telegram.ui.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramWallpaperManager;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P1-8 Per-chat wallpaper, custom image/video wallpaper and Saved Messages chat. */
public class HihigramWallpaperActivity extends HihigramSettingsPageActivity {
    private static final int REQUEST_IMAGE = 4101;
    private static final int REQUEST_VIDEO = 4102;

    @Override
    protected CharSequence getPageTitle() {
        return getString(R.string.HihigramWallpaperTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(getString(R.string.HihigramWallpaperInfo));
        page.toggle(HihigramFeatureKeys.PER_CHAT_WALLPAPER_ENABLED,
                getString(R.string.HihigramWallpaperPerChat),
                getString(R.string.HihigramWallpaperPerChatAbout), false);
        page.header(getString(R.string.HihigramWallpaperCustomHeader));
        page.text(HihigramFeatureKeys.CUSTOM_WALLPAPER_URI,
                getString(R.string.HihigramWallpaperImageUri),
                getString(R.string.HihigramWallpaperUriHint), "");
        page.action(getString(R.string.HihigramWallpaperPickImage),
                getString(R.string.HihigramWallpaperPickImageAbout), R.drawable.msg_gallery,
                a -> launchPicker(false));
        page.text(HihigramFeatureKeys.CUSTOM_WALLPAPER_VIDEO_URI,
                getString(R.string.HihigramWallpaperVideoUri),
                getString(R.string.HihigramWallpaperUriHint), "");
        page.action(getString(R.string.HihigramWallpaperPickVideo),
                getString(R.string.HihigramWallpaperPickVideoAbout), R.drawable.msg_video,
                a -> launchPicker(true));
        page.numeric(HihigramFeatureKeys.CUSTOM_WALLPAPER_DIM,
                getString(R.string.HihigramWallpaperDim),
                getString(R.string.HihigramWallpaperDimAbout), "0");
        page.header(getString(R.string.HihigramWallpaperSavedHeader));
        page.text(HihigramFeatureKeys.SAVED_MESSAGES_CUSTOM_CHAT,
                getString(R.string.HihigramWallpaperSavedChat),
                getString(R.string.HihigramWallpaperSavedChatHint), "");
        page.action(getString(R.string.HihigramWallpaperClear),
                getString(R.string.HihigramWallpaperClearAbout), R.drawable.msg_delete, a -> {
                    HihigramPrefs.setString(HihigramFeatureKeys.CUSTOM_WALLPAPER_URI, "");
                    HihigramPrefs.setString(HihigramFeatureKeys.CUSTOM_WALLPAPER_VIDEO_URI, "");
                    HihigramWallpaperManager.clearPerChat();
                    refresh();
                    toast(getString(R.string.HihigramWallpaperCleared));
                });
        page.info(getString(R.string.HihigramWallpaperEngineInfo));
    }

    private void launchPicker(boolean video) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(video ? "video/*" : "image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, video ? REQUEST_VIDEO : REQUEST_IMAGE);
        } catch (Exception e) {
            toast(getString(R.string.HihigramWallpaperPickerFailed));
        }
    }

    private void toast(String text) {
        if (getParentActivity() != null) {
            Toast.makeText(getParentActivity(), text, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (requestCode != REQUEST_IMAGE && requestCode != REQUEST_VIDEO) {
            return;
        }
        Uri uri = data.getData();
        try {
            if (getParentActivity() != null) {
                getParentActivity().getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
        } catch (Exception ignored) {
        }
        if (requestCode == REQUEST_IMAGE) {
            HihigramWallpaperManager.setCustomImageUri(uri.toString());
        } else {
            HihigramWallpaperManager.setCustomVideoUri(uri.toString());
        }
        refresh();
    }
}
