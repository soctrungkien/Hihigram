package tw.nekomimi.nekogram.stickers;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.ui.DocumentSelectActivity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

/**
 * Pack creation form: builds a sticker or emoji pack from pictures, videos
 * (.webm) or animated stickers (.tgs) picked from the device.
 */
public class StickerPackCreateActivity extends BaseFragment {

    private static final int ID_TYPE = 1;
    private static final int ID_TITLE = 2;
    private static final int ID_SHORT_NAME = 3;
    private static final int ID_EMOJI = 4;
    private static final int ID_PICK = 5;
    private static final int ID_CREATE = 6;

    private static final int REQ_PICK_MEDIA = 601;

    private UniversalRecyclerView listView;
    private String title = "";
    private String shortName = "";
    private String emoji = StickerPackPrefs.defaultEmoji();
    private boolean emojiPack;
    private boolean busy;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(getString(R.string.HihigramStickerNewPack));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        FrameLayout content = new FrameLayout(context);
        content.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray, resourceProvider));
        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, null);
        listView.setSections();
        listView.adapter.setApplyBackground(false);
        content.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        actionBar.setAdaptiveBackground(listView);
        fragmentView = content;
        return content;
    }

    private void updateList() {
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.HihigramStickerNewPack)));

        items.add(UItem.asButton(ID_TYPE, emojiPack ? R.drawable.msg_emoji_smiles : R.drawable.msg_sticker,
                getString(R.string.HihigramStickerPackType),
                emojiPack ? getString(R.string.HihigramStickerKindEmoji) : getString(R.string.HihigramStickerKindSticker)));

        items.add(UItem.asButton(ID_TITLE, R.drawable.msg_edit,
                getString(R.string.StickerPackName),
                TextUtils.isEmpty(title) ? getString(R.string.HihigramStickerPackTitleHint) : title));

        items.add(UItem.asButton(ID_SHORT_NAME, R.drawable.msg_link,
                getString(R.string.StickerPackShortName),
                TextUtils.isEmpty(shortName) ? getString(R.string.HihigramStickerShortNameAuto) : shortName));

        UItem emojiItem = UItem.asButton(ID_EMOJI,
                StickerIconUtils.normalized(getParentActivity(), R.drawable.msg_rate_down, 24),
                getString(R.string.HihigramStickerEmojiForNew));
        emojiItem.textValue = emoji;
        items.add(emojiItem);

        items.add(UItem.asShadow(getString(R.string.HihigramStickerCreateHint)));

        UItem pick = UItem.asButton(ID_PICK, R.drawable.msg_gallery, getString(R.string.HihigramStickerPickMedia));
        pick.accent = true;
        items.add(pick);
        items.add(UItem.asButton(ID_CREATE, R.drawable.msg_add, getString(R.string.HihigramStickerCreateAction)));
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (busy) {
            return;
        }
        switch (item.id) {
            case ID_TYPE:
                StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerPackType), new CharSequence[]{
                        getString(R.string.HihigramStickerKindSticker),
                        getString(R.string.HihigramStickerKindEmoji)
                }, which -> {
                    emojiPack = which == 1;
                    updateList();
                });
                break;
            case ID_TITLE:
                StickerPackDialogs.showTextInput(this, getString(R.string.StickerPackName),
                        getString(R.string.HihigramStickerPackTitleHint), title, value -> {
                            title = value;
                            updateList();
                        });
                break;
            case ID_SHORT_NAME:
                StickerPackDialogs.showTextInput(this, getString(R.string.StickerPackShortName),
                        getString(R.string.HihigramStickerShortNameHint), shortName, value -> {
                            shortName = value;
                            updateList();
                        });
                break;
            case ID_EMOJI:
                StickerPackDialogs.showTextInput(this, getString(R.string.HihigramStickerEmojiForNew),
                        getString(R.string.HihigramStickerEmojiHint), emoji, value -> {
                            if (!TextUtils.isEmpty(value)) {
                                emoji = value;
                                updateList();
                            }
                        });
                break;
            case ID_PICK:
            case ID_CREATE:
                if (TextUtils.isEmpty(title)) {
                    showError(getString(R.string.HihigramStickerTitleRequired));
                    return;
                }
                startMediaPicker();
                break;
        }
    }

    private void startMediaPicker() {
        int picker = StickerPackPrefs.pickerMode();
        if (picker == StickerPackPrefs.PICKER_TELEGRAM) {
            DocumentSelectActivity fragment = new DocumentSelectActivity(false);
            fragment.setMaxSelectedFiles(emojiPack ? StickerPackUtils.MAX_EMOJIS_PER_PACK : StickerPackUtils.MAX_STICKERS_PER_PACK);
            fragment.setAllowPhoto(true);
            fragment.setDelegate(new DocumentSelectActivity.DocumentSelectActivityDelegate() {
                @Override
                public void didSelectFiles(DocumentSelectActivity activity, ArrayList<String> files, String caption, boolean notify, int scheduleDate) {
                    activity.finishFragment();
                    if (files != null && !files.isEmpty()) {
                        startCreate(files);
                    }
                }

                @Override
                public void didSelectPhotos(ArrayList<SendMessagesHelper.SendingMediaInfo> photos, boolean notify, int scheduleDate) {
                    fragment.finishFragment();
                    ArrayList<String> paths = new ArrayList<>();
                    if (photos != null) {
                        for (SendMessagesHelper.SendingMediaInfo info : photos) {
                            if (info == null) {
                                continue;
                            }
                            if (!TextUtils.isEmpty(info.path)) {
                                paths.add(info.path);
                            } else if (info.uri != null) {
                                String path = resolvePath(info.uri);
                                if (!TextUtils.isEmpty(path)) {
                                    paths.add(path);
                                }
                            }
                        }
                    }
                    if (!paths.isEmpty()) {
                        startCreate(paths);
                    }
                }

                @Override
                public void startDocumentSelectActivity() {
                }
            });
            presentFragment(fragment);
        } else {
            Intent intent;
            if (picker == StickerPackPrefs.PICKER_DEVICE) {
                intent = new Intent(Intent.ACTION_PICK);
                intent.setType("image/*");
            } else {
                intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
            }
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try {
                startActivityForResult(Intent.createChooser(intent, getString(R.string.HihigramStickerPickMedia)), REQ_PICK_MEDIA);
            } catch (Exception e) {
                FileLog.e(e);
                showError(getString(R.string.HihigramStickerNoPicker));
            }
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_PICK_MEDIA || resultCode != Activity.RESULT_OK || data == null) {
            return;
        }
        ArrayList<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                if (uri != null) {
                    uris.add(uri);
                }
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        ArrayList<String> paths = new ArrayList<>();
        for (Uri uri : uris) {
            String path = resolvePath(uri);
            if (!TextUtils.isEmpty(path)) {
                paths.add(path);
            }
        }
        if (!paths.isEmpty()) {
            startCreate(paths);
        }
    }

    private String resolvePath(Uri uri) {
        String path = AndroidUtilities.getPath(uri);
        if (!TextUtils.isEmpty(path)) {
            return path;
        }
        String ext = "jpg";
        try {
            String mime = ApplicationLoader.applicationContext.getContentResolver().getType(uri);
            if (mime != null) {
                if (mime.startsWith("video/")) {
                    ext = "mp4";
                } else if (mime.contains("webp")) {
                    ext = "webp";
                } else if (mime.contains("png")) {
                    ext = "png";
                }
            }
        } catch (Exception ignore) {
        }
        return MediaController.copyFileToCache(uri, ext);
    }

    private void startCreate(ArrayList<String> paths) {
        if (busy) {
            return;
        }
        final String packTitle = title.trim();
        if (TextUtils.isEmpty(packTitle)) {
            showError(getString(R.string.HihigramStickerTitleRequired));
            return;
        }
        busy = true;
        StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this, getString(R.string.HihigramStickerPreparing));
        StickerPackUtils.resolveShortName(currentAccount, packTitle, shortName, (resolved, error) -> {
            if (resolved == null) {
                busy = false;
                if (progress != null) {
                    progress.dismiss();
                }
                if ("occupied".equals(error)) {
                    showError(getString(R.string.HihigramStickerShortNameTaken));
                } else if ("invalid".equals(error)) {
                    showError(getString(R.string.HihigramStickerInvalidShortName));
                } else {
                    showError(LocaleController.formatString(R.string.HihigramStickerCreateError, StickerPackDialogs.errorText(error)));
                }
                return;
            }
            int limit = emojiPack ? StickerPackUtils.MAX_EMOJIS_PER_PACK : StickerPackUtils.MAX_STICKERS_PER_PACK;
            Utilities.globalQueue.postRunnable(() -> {
                ArrayList<StickerUploader.Media> media = new ArrayList<>();
                HashSet<String> hashes = new HashSet<>();
                for (String path : paths) {
                    if (media.size() >= limit) {
                        break;
                    }
                    if (StickerPackPrefs.skipDuplicates()) {
                        String hash = StickerPackUtils.sha256OfFile(new java.io.File(path));
                        if (!hashes.add(hash)) {
                            continue;
                        }
                    }
                    if (StickerPackUtils.isVideoExtension(path) && !path.toLowerCase(Locale.ROOT).endsWith(".webm")) {
                        continue;
                    }
                    if (StickerPackUtils.isAnimatedSticker(path)) {
                        java.io.File file = StickerUploader.copyToTemp(new java.io.File(path));
                        media.add(new StickerUploader.Media(file, emoji, StickerPackUtils.mimeForPath(path)));
                    } else {
                        java.io.File webp = StickerPackUtils.prepareStickerFile(path, emojiPack);
                        if (webp != null) {
                            media.add(new StickerUploader.Media(webp, emoji, "image/webp"));
                        }
                    }
                }
                AndroidUtilities.runOnUIThread(() -> {
                    if (progress != null) {
                        progress.dismiss();
                    }
                    if (media.isEmpty()) {
                        busy = false;
                        showError(getString(R.string.HihigramStickerUnsupportedFile));
                        return;
                    }
                    runCreate(packTitle, resolved, media);
                });
            });
        });
    }

    private void runCreate(String packTitle, String resolvedShortName, ArrayList<StickerUploader.Media> media) {
        StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this,
                LocaleController.formatString(R.string.HihigramStickerUploading, 0, media.size()));
        new StickerUploader(currentAccount, media, null, packTitle, resolvedShortName, emojiPack, new StickerUploader.Callback() {
            @Override
            public void onProgress(int done, int total) {
                if (progress != null) {
                    progress.setText(LocaleController.formatString(R.string.HihigramStickerUploading, done, total));
                    progress.setProgress(done, total);
                }
            }

            @Override
            public void onFinished(TLRPC.TL_messages_stickerSet lastSet, int added, String error) {
                busy = false;
                if (progress != null) {
                    progress.dismiss();
                }
                if (lastSet != null) {
                    MediaDataController.getInstance(currentAccount).toggleStickerSet(null, lastSet, 2, null, false, false);
                    StickerPackUtils.invalidateMyPacks();
                    BulletinFactory.of(StickerPackCreateActivity.this)
                            .createSimpleBulletin(R.raw.contact_check, getString(R.string.StickerPackCreated))
                            .show();
                    finishFragment();
                } else {
                    showError(LocaleController.formatString(R.string.HihigramStickerCreateError, StickerPackDialogs.errorText(error)));
                }
            }
        }).start();
    }

    private void showError(String text) {
        if (getParentActivity() == null) {
            return;
        }
        BulletinFactory.of(this).createErrorBulletin(text).show();
    }
}
