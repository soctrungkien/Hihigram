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
import android.widget.LinearLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.StickersAlert;
import org.telegram.ui.Components.StickersDialogs;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;
import org.telegram.ui.DocumentSelectActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;

/**
 * Pack list of the native Sticker Pack Manager: browse, search, sort, create,
 * rename, clone, transfer and delete sticker and emoji packs.
 */
public class StickerPacksActivity extends BaseFragment {

    private static final String EXTRA_MODE = "mode";
    private static final int MODE_MANAGE = 0;
    private static final int MODE_BULK_ADD = 1;

    private static final int MENU_CREATE = 1;
    private static final int MENU_REFRESH = 2;
    private static final int MENU_SORT = 3;

    private static final int REQ_PICK_MEDIA = 501;
    private static final int REQ_PICK_ICON = 502;

    private UniversalRecyclerView listView;
    private final ArrayList<TLRPC.StickerSetCovered> allPacks = new ArrayList<>();
    private final ArrayList<TLRPC.StickerSetCovered> shownPacks = new ArrayList<>();
    private boolean loading;
    private boolean reloadAfterLoad;
    private String loadError;
    private String query;
    private int sortMode;
    private int mode = MODE_MANAGE;
    private TLRPC.StickerSet pendingSet;

    public StickerPacksActivity() {
        super();
    }

    public StickerPacksActivity(android.os.Bundle args) {
        super(args);
        if (args != null) {
            mode = args.getInt(EXTRA_MODE, MODE_MANAGE);
        }
    }

    public static StickerPacksActivity forBulkAdd() {
        android.os.Bundle args = new android.os.Bundle();
        args.putInt(EXTRA_MODE, MODE_BULK_ADD);
        return new StickerPacksActivity(args);
    }

    @Override
    public boolean onFragmentCreate() {
        if (getArguments() != null) {
            mode = getArguments().getInt(EXTRA_MODE, MODE_MANAGE);
        }
        sortMode = StickerPackPrefs.sortMode();
        loadPacks(false);
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(mode == MODE_BULK_ADD
                ? getString(R.string.HihigramStickerBulkAdd)
                : getString(R.string.HihigramStickerMyPacks));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == MENU_CREATE) {
                    presentFragment(new StickerPackCreateActivity());
                } else if (id == MENU_REFRESH) {
                    StickerPackUtils.invalidateMyPacks();
                    loadPacks(true);
                } else if (id == MENU_SORT) {
                    showSortDialog();
                }
            }
        });
        ActionBarMenu menu = actionBar.createMenu();
        ActionBarMenuItem searchItem = menu.addItem(0, R.drawable.ic_ab_search)
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchCollapse() {
                        query = null;
                        rebuild();
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        String text = editText.getText().toString().trim();
                        query = text.isEmpty() ? null : text;
                        rebuild();
                    }
                });
        searchItem.setSearchFieldHint(getString(R.string.HihigramStickerSearchPacksHint));
        menu.addItem(MENU_SORT, R.drawable.msg_filter);
        menu.addItem(MENU_REFRESH, R.drawable.msg_retry);
        menu.addItem(MENU_CREATE, R.drawable.msg_add);

        FrameLayout content = new FrameLayout(context);
        content.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray, resourceProvider));
        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, this::onLongClick);
        listView.setSections();
        listView.adapter.setApplyBackground(false);
        content.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        actionBar.setAdaptiveBackground(listView);
        fragmentView = content;
        return content;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mode == MODE_MANAGE) {
            if (!StickerPackUtils.isMyPacksLoaded()) {
                loadPacks(true);
            } else {
                rebuild();
            }
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (resultCode != Activity.RESULT_OK || data == null || pendingSet == null) {
            return;
        }
        ArrayList<String> paths = resolveUris(data);
        if (paths.isEmpty()) {
            return;
        }
        if (requestCode == REQ_PICK_MEDIA) {
            promptEmojiThenAdd(pendingSet, paths);
        } else if (requestCode == REQ_PICK_ICON) {
            String path = paths.get(0);
            setPackIcon(pendingSet, path);
        }
    }

    /* ------------------------------------------------------------------ */
    /* Loading                                                            */
    /* ------------------------------------------------------------------ */

    private void loadPacks(boolean force) {
        if (loading) {
            if (force) {
                reloadAfterLoad = true;
            }
            return;
        }
        loading = true;
        loadError = null;
        notifyList();
        if (!force && !StickerPackPrefs.autoRefreshCache() && StickerPackUtils.isMyPacksLoaded()) {
            applyPacks(StickerPackUtils.getCachedMyPacks());
            loading = false;
            notifyList();
            return;
        }
        StickerPackUtils.fetchMyPacks(currentAccount, (sets, error) -> {
            loading = false;
            if (sets != null) {
                applyPacks(sets);
            } else {
                loadError = error;
                if (StickerPackUtils.isMyPacksLoaded()) {
                    applyPacks(StickerPackUtils.getCachedMyPacks());
                }
            }
            notifyList();
            if (reloadAfterLoad) {
                reloadAfterLoad = false;
                loadPacks(true);
            }
        });
    }

    private void applyPacks(ArrayList<TLRPC.StickerSetCovered> sets) {
        allPacks.clear();
        if (sets != null) {
            allPacks.addAll(sets);
        }
        int total = 0;
        for (TLRPC.StickerSetCovered covered : allPacks) {
            if (covered.set != null) {
                total += covered.set.count;
            }
        }
        StickerPackPrefs.noteDocumentCount(total);
        rebuild();
    }

    private void rebuild() {
        shownPacks.clear();
        String q = query == null ? null : query.toLowerCase(Locale.ROOT);
        for (TLRPC.StickerSetCovered covered : allPacks) {
            if (covered == null || covered.set == null) {
                continue;
            }
            if (q != null) {
                String title = covered.set.title == null ? "" : covered.set.title.toLowerCase(Locale.ROOT);
                String shortName = covered.set.short_name == null ? "" : covered.set.short_name.toLowerCase(Locale.ROOT);
                if (!title.contains(q) && !shortName.contains(q)) {
                    continue;
                }
            }
            shownPacks.add(covered);
        }
        if (sortMode == StickerPackPrefs.SORT_NAME) {
            shownPacks.sort((a, b) -> String.valueOf(a.set.title).compareToIgnoreCase(String.valueOf(b.set.title)));
        } else if (sortMode == StickerPackPrefs.SORT_COUNT) {
            shownPacks.sort((a, b) -> Integer.compare(b.set.count, a.set.count));
        } else if (StickerPackPrefs.recentFirst()) {
            shownPacks.sort((a, b) -> Long.compare(StickerPackPrefs.lastUsed(b.set.id), StickerPackPrefs.lastUsed(a.set.id)));
        }
        notifyList();
    }

    private void notifyList() {
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    /* ------------------------------------------------------------------ */
    /* List                                                               */
    /* ------------------------------------------------------------------ */

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (mode == MODE_BULK_ADD) {
            items.add(UItem.asShadow(getString(R.string.HihigramStickerSelectPackForBulk)));
        } else {
            items.add(UItem.asShadow(LocaleController.formatString(R.string.HihigramStickerMyPacksHint, allPacks.size())));
        }
        if (loading && allPacks.isEmpty()) {
            items.add(UItem.asShadow(getString(R.string.HihigramStickerLoading)));
            return;
        }
        if (loadError != null && allPacks.isEmpty()) {
            items.add(UItem.asShadow(LocaleController.formatString(R.string.HihigramStickerLoadError, loadError)));
            items.add(UItem.asButton(900_001, R.drawable.msg_retry, getString(R.string.HihigramStickerRetry)));
            return;
        }
        if (shownPacks.isEmpty()) {
            if (query != null) {
                items.add(UItem.asShadow(getString(R.string.HihigramStickerNothingFound)));
            } else {
                items.add(UItem.asShadow(getString(R.string.HihigramStickerNoPacks)));
                items.add(UItem.asShadow(getString(R.string.HihigramStickerNoPacksHint)));
                items.add(UItem.asButton(900_002, R.drawable.msg_add, getString(R.string.HihigramStickerCreatePack)));
            }
            return;
        }
        for (int i = 0; i < shownPacks.size(); i++) {
            TLRPC.StickerSet set = shownPacks.get(i).set;
            int icon;
            if (set.emojis) {
                icon = R.drawable.msg_emoji_smiles;
            } else if (set.masks) {
                icon = R.drawable.msg_mask;
            } else {
                icon = R.drawable.msg_sticker;
            }
            items.add(UItem.asButton(i, icon, set.title, packSubtitle(set)));
        }
    }

    private String packSubtitle(TLRPC.StickerSet set) {
        return LocaleController.formatString(R.string.HihigramStickerPackSubtitle,
                set.count, StickerPackUtils.getPackLimit(set), set.short_name, kindLabel(set));
    }

    private String kindLabel(TLRPC.StickerSet set) {
        if (set.emojis) {
            return getString(R.string.HihigramStickerKindEmoji);
        }
        if (set.masks) {
            return getString(R.string.HihigramStickerKindMask);
        }
        return getString(R.string.HihigramStickerKindSticker);
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == 900_001) {
            loadPacks(true);
            return;
        }
        if (item.id == 900_002) {
            presentFragment(new StickerPackCreateActivity());
            return;
        }
        if (item.id < 0 || item.id >= shownPacks.size()) {
            return;
        }
        TLRPC.StickerSet set = shownPacks.get(item.id).set;
        if (mode == MODE_BULK_ADD) {
            startAddFromPicker(set);
        } else {
            showPackActions(set);
        }
    }

    private boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id < 0 || item.id >= shownPacks.size()) {
            return false;
        }
        showPackActions(shownPacks.get(item.id).set);
        return true;
    }

    private void showSortDialog() {
        StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerSort), new CharSequence[]{
                getString(R.string.HihigramStickerSortRecent),
                getString(R.string.HihigramStickerSortName),
                getString(R.string.HihigramStickerSortCount)
        }, which -> {
            sortMode = which;
            StickerPackPrefs.setSortMode(which);
            rebuild();
        });
    }

    /* ------------------------------------------------------------------ */
    /* Pack actions                                                       */
    /* ------------------------------------------------------------------ */

    private void showPackActions(TLRPC.StickerSet set) {
        StickerPackPrefs.markPackUsed(set.id);
        CharSequence[] entries = new CharSequence[]{
                getString(R.string.HihigramStickerOpenPack),
                getString(R.string.HihigramStickerAddStickers),
                getString(R.string.HihigramStickerSortStickers),
                getString(R.string.HihigramStickerRename),
                getString(R.string.HihigramStickerCopyLink),
                getString(R.string.HihigramStickerClone),
                getString(R.string.HihigramStickerTransfer),
                getString(R.string.HihigramStickerSetIcon),
                getString(R.string.HihigramStickerDelete)
        };
        StickerPackDialogs.showItems(this, set.title, entries, which -> {
            switch (which) {
                case 0:
                    openPack(set);
                    break;
                case 1:
                    showAddSourceMenu(set);
                    break;
                case 2:
                    showStickerSortDialog(set);
                    break;
                case 3:
                    renamePack(set);
                    break;
                case 4:
                    copyLink(set);
                    break;
                case 5:
                    showCloneDialog(set);
                    break;
                case 6:
                    showTransferDialog(set);
                    break;
                case 7:
                    pickPackIcon(set);
                    break;
                case 8:
                    deletePack(set);
                    break;
            }
        });
    }

    private void openPack(TLRPC.StickerSet set) {
        if (getParentActivity() == null) {
            return;
        }
        TLRPC.TL_messages_stickerSet loaded = MediaDataController.getInstance(currentAccount).getStickerSetById(set.id);
        boolean force = loaded == null || loaded.documents == null || loaded.documents.isEmpty();
        StickersAlert alert = new StickersAlert(getParentActivity(), this,
                MediaDataController.getInputStickerSet(set), loaded, null, resourceProvider, force);
        alert.show();
    }

    private void copyLink(TLRPC.StickerSet set) {
        String link = StickerPackUtils.getLink(set);
        if (AndroidUtilities.addToClipboard(link)) {
            BulletinFactory.of(this).createCopyBulletin(getString(R.string.HihigramStickerLinkCopied)).show();
        }
    }

    private void renamePack(TLRPC.StickerSet set) {
        if (getParentActivity() == null) {
            return;
        }
        StickersDialogs.showNameEditorDialog(set, resourceProvider, getParentActivity(), (name, done) -> {
            String title = name == null ? "" : name.toString().trim();
            if (TextUtils.isEmpty(title)) {
                if (done != null) {
                    done.run(false);
                }
                return;
            }
            TLRPC.TL_stickers_renameStickerSet req = new TLRPC.TL_stickers_renameStickerSet();
            req.stickerset = MediaDataController.getInputStickerSet(set);
            req.title = title;
            ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                if (done != null) {
                    done.run(error == null);
                }
                if (error == null) {
                    set.title = title;
                    if (response instanceof TLRPC.TL_messages_stickerSet) {
                        MediaDataController.getInstance(currentAccount).putStickerSet((TLRPC.TL_messages_stickerSet) response);
                    }
                    StickerPackUtils.invalidateMyPacks();
                    loadPacks(true);
                    bulletin(LocaleController.formatString(R.string.HihigramStickerRenamed, title));
                } else {
                    errorBulletin(LocaleController.formatString(R.string.HihigramStickerRenameError, error.text));
                }
            }));
        });
    }

    private void deletePack(TLRPC.StickerSet set) {
        StickerPackDialogs.showConfirm(this,
                getString(R.string.HihigramStickerDeleteConfirmTitle),
                LocaleController.formatString(R.string.HihigramStickerDeleteConfirmText, set.title, set.short_name),
                getString(R.string.Delete), true, () -> {
                    TLRPC.TL_stickers_deleteStickerSet req = new TLRPC.TL_stickers_deleteStickerSet();
                    req.stickerset = MediaDataController.getInputStickerSet(set);
                    ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                        if (error == null) {
                            removeLocally(set);
                            bulletin(LocaleController.formatString(R.string.HihigramStickerDeleted, set.title));
                        } else {
                            errorBulletin(LocaleController.formatString(R.string.HihigramStickerDeleteError, error.text));
                        }
                    }));
                });
    }

    private void removeLocally(TLRPC.StickerSet set) {
        MediaDataController mdc = MediaDataController.getInstance(currentAccount);
        mdc.getStickerSets(MediaDataController.TYPE_IMAGE).removeIf(entry -> entry.set != null && entry.set.id == set.id);
        mdc.getStickerSets(MediaDataController.TYPE_EMOJI).removeIf(entry -> entry.set != null && entry.set.id == set.id);
        mdc.loadStickers(MediaDataController.TYPE_IMAGE, false, true, true);
        mdc.loadStickers(MediaDataController.TYPE_EMOJI, false, true, true);
        StickerPackUtils.invalidateMyPacks();
        loadPacks(true);
    }

    /* ------------------------------------------------------------------ */
    /* Adding stickers                                                    */
    /* ------------------------------------------------------------------ */

    private void showAddSourceMenu(TLRPC.StickerSet set) {
        StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerAddStickers), new CharSequence[]{
                getString(R.string.HihigramStickerAddFromGallery),
                getString(R.string.HihigramStickerAddFromPack)
        }, which -> {
            if (which == 0) {
                startAddFromPicker(set);
            } else {
                showSourcePackPicker(set);
            }
        });
    }

    private int remainingSlots(TLRPC.StickerSet set) {
        return Math.max(0, StickerPackUtils.getPackLimit(set) - set.count);
    }

    private void startAddFromPicker(TLRPC.StickerSet set) {
        if (remainingSlots(set) <= 0) {
            errorBulletin(LocaleController.formatString(R.string.HihigramStickerPackFull, StickerPackUtils.getPackLimit(set)));
            return;
        }
        StickerPackPrefs.markPackUsed(set.id);
        pendingSet = set;
        int picker = StickerPackPrefs.pickerMode();
        if (picker == StickerPackPrefs.PICKER_TELEGRAM) {
            DocumentSelectActivity fragment = new DocumentSelectActivity(false);
            fragment.setMaxSelectedFiles(remainingSlots(set));
            fragment.setAllowPhoto(true);
            fragment.setDelegate(new DocumentSelectActivity.DocumentSelectActivityDelegate() {
                @Override
                public void didSelectFiles(DocumentSelectActivity activity, ArrayList<String> files, String caption, boolean notify, int scheduleDate) {
                    activity.finishFragment();
                    if (files != null && !files.isEmpty()) {
                        promptEmojiThenAdd(set, files);
                    }
                }

                @Override
                public void didSelectPhotos(ArrayList<SendMessagesHelper.SendingMediaInfo> photos, boolean notify, int scheduleDate) {
                    fragment.finishFragment();
                    ArrayList<String> paths = collectMediaPaths(photos);
                    if (!paths.isEmpty()) {
                        promptEmojiThenAdd(set, paths);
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
                errorBulletin(getString(R.string.HihigramStickerNoPicker));
            }
        }
    }

    private ArrayList<String> collectMediaPaths(ArrayList<SendMessagesHelper.SendingMediaInfo> photos) {
        ArrayList<String> paths = new ArrayList<>();
        if (photos == null) {
            return paths;
        }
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
        return paths;
    }

    private ArrayList<String> resolveUris(Intent data) {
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
        return paths;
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

    private void promptEmojiThenAdd(TLRPC.StickerSet set, ArrayList<String> paths) {
        if (paths.isEmpty()) {
            return;
        }
        if (StickerPackPrefs.autoEmoji()) {
            prepareAndAdd(set, paths, StickerPackPrefs.defaultEmoji());
        } else {
            StickerPackDialogs.showTextInput(this,
                    LocaleController.formatString(R.string.HihigramStickerAddToPackTitle, set.title),
                    getString(R.string.HihigramStickerEmojiHint),
                    StickerPackPrefs.defaultEmoji(),
                    emoji -> prepareAndAdd(set, paths, TextUtils.isEmpty(emoji) ? StickerPackPrefs.defaultEmoji() : emoji));
        }
    }

    private void prepareAndAdd(TLRPC.StickerSet set, ArrayList<String> paths, String emoji) {
        final int max = remainingSlots(set);
        if (max <= 0) {
            errorBulletin(LocaleController.formatString(R.string.HihigramStickerPackFull, StickerPackUtils.getPackLimit(set)));
            return;
        }
        StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this, getString(R.string.HihigramStickerPreparing));
        Utilities.globalQueue.postRunnable(() -> {
            ArrayList<StickerUploader.Media> media = new ArrayList<>();
            HashSet<String> hashes = new HashSet<>();
            for (String path : paths) {
                if (media.size() >= max) {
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
                    java.io.File webp = StickerPackUtils.prepareStickerFile(path, set.emojis);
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
                    errorBulletin(getString(R.string.HihigramStickerUnsupportedFile));
                    return;
                }
                runUploader(set, media);
            });
        });
    }

    private void runUploader(TLRPC.StickerSet set, ArrayList<StickerUploader.Media> media) {
        StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this,
                LocaleController.formatString(R.string.HihigramStickerUploading, 0, media.size()));
        new StickerUploader(currentAccount, media, set, null, null, set.emojis, new StickerUploader.Callback() {
            @Override
            public void onProgress(int done, int total) {
                if (progress != null) {
                    progress.setText(LocaleController.formatString(R.string.HihigramStickerUploading, done, total));
                    progress.setProgress(done, total);
                }
            }

            @Override
            public void onFinished(TLRPC.TL_messages_stickerSet lastSet, int added, String error) {
                if (progress != null) {
                    progress.dismiss();
                }
                if (lastSet != null) {
                    applyUpdatedSet(lastSet);
                }
                if (error == null) {
                    bulletin(LocaleController.formatString(R.string.HihigramStickerAddedCount, added));
                } else if (added > 0) {
                    bulletin(LocaleController.formatString(R.string.HihigramStickerAddedPartial, added, StickerPackDialogs.errorText(error)));
                } else {
                    errorBulletin(LocaleController.formatString(R.string.HihigramStickerAddError, StickerPackDialogs.errorText(error)));
                }
                StickerPackUtils.invalidateMyPacks();
                loadPacks(true);
            }
        }).start();
    }

    private void applyUpdatedSet(TLRPC.TL_messages_stickerSet set) {
        if (set == null || set.set == null) {
            return;
        }
        for (TLRPC.StickerSetCovered covered : allPacks) {
            if (covered.set != null && covered.set.id == set.set.id) {
                covered.set = set.set;
                break;
            }
        }
    }

    private void showSourcePackPicker(TLRPC.StickerSet target) {
        ArrayList<TLRPC.StickerSetCovered> candidates = new ArrayList<>();
        for (TLRPC.StickerSetCovered covered : allPacks) {
            if (covered.set != null && covered.set.id != target.id
                    && covered.set.emojis == target.emojis
                    && covered.set.masks == target.masks) {
                candidates.add(covered);
            }
        }
        if (candidates.isEmpty()) {
            bulletin(getString(R.string.HihigramStickerNoOtherPacks));
            return;
        }
        CharSequence[] titles = new CharSequence[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            TLRPC.StickerSet set = candidates.get(i).set;
            titles[i] = set.title + " (" + set.count + ")";
        }
        StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerSelectSourcePack), titles, which -> {
            TLRPC.StickerSet source = candidates.get(which).set;
            StickerPackUtils.fetchFullSet(currentAccount, source, (full, error) -> {
                if (full == null) {
                    errorBulletin(LocaleController.formatString(R.string.HihigramStickerLoadError, error));
                    return;
                }
                StickerPackDialogs.showItems(this, full.set.title, new CharSequence[]{
                        getString(R.string.HihigramStickerCopyAll),
                        getString(R.string.HihigramStickerMoveAll)
                }, option -> addDocuments(target, full, option == 1));
            });
        });
    }

    private void addDocuments(TLRPC.StickerSet target, TLRPC.TL_messages_stickerSet source, boolean move) {
        int free = remainingSlots(target);
        if (free <= 0) {
            errorBulletin(LocaleController.formatString(R.string.HihigramStickerPackFull, StickerPackUtils.getPackLimit(target)));
            return;
        }
        ArrayList<TLRPC.Document> documents = new ArrayList<>(source.documents);
        if (documents.size() > free) {
            documents = new ArrayList<>(documents.subList(0, free));
        }
        if (documents.isEmpty()) {
            return;
        }
        StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this,
                LocaleController.formatString(R.string.HihigramStickerProcessingCount, 0, documents.size()));
        addDocumentAt(target, source, documents, 0, 0, move, progress);
    }

    private void addDocumentAt(TLRPC.StickerSet target, TLRPC.TL_messages_stickerSet source,
                               ArrayList<TLRPC.Document> documents, int index, int added,
                               boolean move, StickerPackDialogs.Progress progress) {
        if (index >= documents.size()) {
            if (progress != null) {
                progress.dismiss();
            }
            bulletin(LocaleController.formatString(R.string.HihigramStickerAddedCount, added));
            StickerPackUtils.invalidateMyPacks();
            loadPacks(true);
            if (move) {
                removeMovedDocuments(source, documents.subList(0, added));
            }
            return;
        }
        TLRPC.Document document = documents.get(index);
        TLRPC.TL_inputStickerSetItem item = MediaDataController.getInputStickerSetItem(document,
                StickerPackUtils.getEmojiForDocument(source, document, StickerPackPrefs.defaultEmoji()));
        TLRPC.TL_stickers_addStickerToSet req = new TLRPC.TL_stickers_addStickerToSet();
        req.stickerset = MediaDataController.getInputStickerSet(target);
        req.sticker = item;
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.TL_messages_stickerSet) {
                MediaDataController.getInstance(currentAccount).putStickerSet((TLRPC.TL_messages_stickerSet) response);
                if (progress != null) {
                    progress.setText(LocaleController.formatString(R.string.HihigramStickerProcessingCount, index + 1, documents.size()));
                    progress.setProgress(index + 1, documents.size());
                }
                addDocumentAt(target, source, documents, index + 1, added + 1, move, progress);
            } else {
                if (progress != null) {
                    progress.dismiss();
                }
                errorBulletin(LocaleController.formatString(R.string.HihigramStickerAddError, error != null ? error.text : "unknown"));
                StickerPackUtils.invalidateMyPacks();
                loadPacks(true);
            }
        }));
    }

    private void removeMovedDocuments(TLRPC.TL_messages_stickerSet source, java.util.List<TLRPC.Document> documents) {
        if (documents.isEmpty()) {
            return;
        }
        TLRPC.Document document = documents.get(0);
        TLRPC.TL_stickers_removeStickerFromSet req = new TLRPC.TL_stickers_removeStickerFromSet();
        req.sticker = StickerPackUtils.getInputDocument(document);
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.TL_messages_stickerSet) {
                MediaDataController.getInstance(currentAccount).putStickerSet((TLRPC.TL_messages_stickerSet) response);
            }
            if (documents.size() > 1) {
                removeMovedDocuments(source, documents.subList(1, documents.size()));
            }
        }));
    }

    /* ------------------------------------------------------------------ */
    /* Sorting stickers                                                   */
    /* ------------------------------------------------------------------ */

    private void showStickerSortDialog(TLRPC.StickerSet set) {
        StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerSortStickers), new CharSequence[]{
                getString(R.string.HihigramStickerSortByEmoji),
                getString(R.string.HihigramStickerSortReverse)
        }, which -> StickerPackUtils.fetchFullSet(currentAccount, set, (full, error) -> {
            if (full == null) {
                errorBulletin(LocaleController.formatString(R.string.HihigramStickerLoadError, error));
                return;
            }
            if (full.documents.size() < 2) {
                bulletin(getString(R.string.HihigramStickerSortNoChanges));
                return;
            }
            ArrayList<Long> original = StickerPackUtils.documentIds(full);
            ArrayList<Long> target = which == 0
                    ? StickerPackUtils.orderByEmoji(full, StickerPackPrefs.defaultEmoji(), false)
                    : new ArrayList<>(original);
            if (which == 1) {
                Collections.reverse(target);
            }
            ArrayList<long[]> moves = StickerPackUtils.computeMinimalPositionMoves(original, target);
            if (moves.isEmpty()) {
                bulletin(getString(R.string.HihigramStickerSortNoChanges));
                return;
            }
            applySortMoves(set, full, moves);
        }));
    }

    private void applySortMoves(TLRPC.StickerSet set, TLRPC.TL_messages_stickerSet full, ArrayList<long[]> moves) {
        StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this, getString(R.string.HihigramStickerSorting));
        applyMoveAt(set, full, moves, 0, progress);
    }

    private void applyMoveAt(TLRPC.StickerSet set, TLRPC.TL_messages_stickerSet full,
                             ArrayList<long[]> moves, int index, StickerPackDialogs.Progress progress) {
        if (index >= moves.size()) {
            if (progress != null) {
                progress.dismiss();
            }
            bulletin(LocaleController.formatString(R.string.HihigramStickerSortApplied, moves.size()));
            StickerPackUtils.invalidateMyPacks();
            loadPacks(true);
            return;
        }
        long[] move = moves.get(index);
        TLRPC.Document document = null;
        for (TLRPC.Document doc : full.documents) {
            if (doc.id == move[0]) {
                document = doc;
                break;
            }
        }
        if (document == null) {
            applyMoveAt(set, full, moves, index + 1, progress);
            return;
        }
        TLRPC.TL_stickers_changeStickerPosition req = new TLRPC.TL_stickers_changeStickerPosition();
        req.sticker = StickerPackUtils.getInputDocument(document);
        req.position = (int) move[1];
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (error != null) {
                if (progress != null) {
                    progress.dismiss();
                }
                errorBulletin(LocaleController.formatString(R.string.HihigramStickerSortError, error.text));
                return;
            }
            if (response instanceof TLRPC.TL_messages_stickerSet) {
                MediaDataController.getInstance(currentAccount).putStickerSet((TLRPC.TL_messages_stickerSet) response);
            }
            if (progress != null) {
                progress.setProgress(index + 1, moves.size());
            }
            applyMoveAt(set, full, moves, index + 1, progress);
        }));
    }

    /* ------------------------------------------------------------------ */
    /* Clone                                                              */
    /* ------------------------------------------------------------------ */

    private void showCloneDialog(TLRPC.StickerSet set) {
        if (getParentActivity() == null) {
            return;
        }
        Context context = getParentActivity();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(4), AndroidUtilities.dp(20), 0);
        EditText titleField = StickerPackDialogs.createField(context, this, getString(R.string.HihigramStickerPackTitleHint),
                LocaleController.formatString(R.string.HihigramStickerCopyTitle, set.title));
        box.addView(titleField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));
        EditText shortField = StickerPackDialogs.createField(context, this, getString(R.string.HihigramStickerShortNameHint), "");
        box.addView(shortField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));

        AlertDialog.Builder builder = new AlertDialog.Builder(context, resourceProvider)
                .setTitle(getString(R.string.HihigramStickerClone))
                .setView(box)
                .setPositiveButton(getString(R.string.StickersCreate), (dialog, which) -> {
                    String title = titleField.getText().toString().trim();
                    String shortName = shortField.getText().toString().trim();
                    if (TextUtils.isEmpty(title)) {
                        errorBulletin(getString(R.string.HihigramStickerTitleRequired));
                        return;
                    }
                    clonePack(set, title, shortName);
                })
                .setNegativeButton(getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    private void clonePack(TLRPC.StickerSet set, String title, String shortName) {
        StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this, getString(R.string.HihigramStickerPreparing));
        StickerPackUtils.fetchFullSet(currentAccount, set, (full, error) -> {
            if (full == null) {
                if (progress != null) {
                    progress.dismiss();
                }
                errorBulletin(LocaleController.formatString(R.string.HihigramStickerLoadError, error));
                return;
            }
            StickerPackUtils.resolveShortName(currentAccount, title, shortName, (resolved, err) -> {
                if (progress != null) {
                    progress.dismiss();
                }
                if (resolved == null) {
                    errorBulletin("occupied".equals(err)
                            ? getString(R.string.HihigramStickerShortNameTaken)
                            : "invalid".equals(err)
                            ? getString(R.string.HihigramStickerInvalidShortName)
                            : LocaleController.formatString(R.string.HihigramStickerCreateError, err));
                    return;
                }
                TLRPC.TL_stickers_createStickerSet req = new TLRPC.TL_stickers_createStickerSet();
                req.user_id = new TLRPC.TL_inputUserSelf();
                req.title = title;
                req.short_name = resolved;
                req.emojis = set.emojis;
                req.masks = set.masks;
                for (TLRPC.Document document : full.documents) {
                    TLRPC.TL_inputStickerSetItem item = MediaDataController.getInputStickerSetItem(document,
                            StickerPackUtils.getEmojiForDocument(full, document, StickerPackPrefs.defaultEmoji()));
                    if (set.masks) {
                        for (TLRPC.DocumentAttribute attribute : document.attributes) {
                            if (attribute instanceof TLRPC.TL_documentAttributeSticker && ((TLRPC.TL_documentAttributeSticker) attribute).mask_coords != null) {
                                item.mask_coords = ((TLRPC.TL_documentAttributeSticker) attribute).mask_coords;
                                item.flags |= 1;
                                break;
                            }
                        }
                    }
                    req.stickers.add(item);
                }
                req.software = "Hihigram";
                req.flags |= 8;
                ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, createError) -> AndroidUtilities.runOnUIThread(() -> {
                    if (response instanceof TLRPC.TL_messages_stickerSet) {
                        TLRPC.TL_messages_stickerSet created = (TLRPC.TL_messages_stickerSet) response;
                        MediaDataController.getInstance(currentAccount).putStickerSet(created);
                        MediaDataController.getInstance(currentAccount).toggleStickerSet(null, created, 2, null, false, false);
                        StickerPackUtils.invalidateMyPacks();
                        loadPacks(true);
                        bulletin(getString(R.string.StickerPackCloned));
                    } else {
                        errorBulletin(LocaleController.formatString(R.string.HihigramStickerCreateError, createError != null ? createError.text : "unknown"));
                    }
                }));
            });
        });
    }

    /* ------------------------------------------------------------------ */
    /* Pack icon                                                          */
    /* ------------------------------------------------------------------ */

    private void pickPackIcon(TLRPC.StickerSet set) {
        pendingSet = set;
        DocumentSelectActivity fragment = new DocumentSelectActivity(false);
        fragment.setMaxSelectedFiles(1);
        fragment.setAllowPhoto(true);
        fragment.setDelegate(new DocumentSelectActivity.DocumentSelectActivityDelegate() {
            @Override
            public void didSelectFiles(DocumentSelectActivity activity, ArrayList<String> files, String caption, boolean notify, int scheduleDate) {
                activity.finishFragment();
                if (files != null && !files.isEmpty()) {
                    setPackIcon(set, files.get(0));
                }
            }

            @Override
            public void didSelectPhotos(ArrayList<SendMessagesHelper.SendingMediaInfo> photos, boolean notify, int scheduleDate) {
                fragment.finishFragment();
                ArrayList<String> paths = collectMediaPaths(photos);
                if (!paths.isEmpty()) {
                    setPackIcon(set, paths.get(0));
                }
            }

            @Override
            public void startDocumentSelectActivity() {
            }
        });
        presentFragment(fragment);
    }

    private void setPackIcon(TLRPC.StickerSet set, String path) {
        StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this, getString(R.string.HihigramStickerPreparing));
        Utilities.globalQueue.postRunnable(() -> {
            java.io.File webp = StickerPackUtils.prepareStickerFile(path, true);
            AndroidUtilities.runOnUIThread(() -> {
                if (webp == null) {
                    if (progress != null) {
                        progress.dismiss();
                    }
                    errorBulletin(getString(R.string.HihigramStickerUnsupportedFile));
                    return;
                }
                StickerUploader.uploadSingle(currentAccount,
                        new StickerUploader.Media(webp, StickerPackPrefs.defaultEmoji(), "image/webp"),
                        (document, error) -> {
                            if (progress != null) {
                                progress.dismiss();
                            }
                            if (document == null) {
                                errorBulletin(LocaleController.formatString(R.string.HihigramStickerAddError, error));
                                return;
                            }
                            applyPackIcon(set, document);
                        });
            });
        });
    }

    private void applyPackIcon(TLRPC.StickerSet set, TLRPC.Document document) {
        TLRPC.TL_stickers_setStickerSetThumb req = new TLRPC.TL_stickers_setStickerSetThumb();
        req.stickerset = MediaDataController.getInputStickerSet(set);
        req.thumb = StickerPackUtils.getInputDocument(document);
        req.flags |= 1;
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (error == null) {
                if (response instanceof TLRPC.TL_messages_stickerSet) {
                    MediaDataController.getInstance(currentAccount).putStickerSet((TLRPC.TL_messages_stickerSet) response);
                }
                bulletin(getString(R.string.HihigramStickerIconUpdated));
                StickerPackUtils.invalidateMyPacks();
                loadPacks(true);
            } else {
                errorBulletin(LocaleController.formatString(R.string.HihigramStickerAddError, error.text));
            }
        }));
    }

    /* ------------------------------------------------------------------ */
    /* Transfer                                                           */
    /* ------------------------------------------------------------------ */

    private void showTransferDialog(TLRPC.StickerSet source) {
        ArrayList<TLRPC.StickerSetCovered> candidates = new ArrayList<>();
        for (TLRPC.StickerSetCovered covered : allPacks) {
            if (covered.set != null && covered.set.id != source.id
                    && covered.set.emojis == source.emojis
                    && covered.set.masks == source.masks) {
                candidates.add(covered);
            }
        }
        if (candidates.isEmpty()) {
            bulletin(getString(R.string.HihigramStickerNoOtherPacks));
            return;
        }
        CharSequence[] titles = new CharSequence[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            TLRPC.StickerSet set = candidates.get(i).set;
            titles[i] = set.title + " (" + set.count + ")";
        }
        StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerSelectTargetPack), titles, which -> {
            TLRPC.StickerSet target = candidates.get(which).set;
            StickerPackUtils.fetchFullSet(currentAccount, source, (full, error) -> {
                if (full == null) {
                    errorBulletin(LocaleController.formatString(R.string.HihigramStickerLoadError, error));
                    return;
                }
                addDocuments(target, full, false);
            });
        });
    }

    /* ------------------------------------------------------------------ */
    /* Helpers                                                            */
    /* ------------------------------------------------------------------ */

    private void bulletin(CharSequence text) {
        if (getParentActivity() == null) {
            return;
        }
        BulletinFactory.of(this).createSimpleBulletin(R.raw.info, text).show();
    }

    private void errorBulletin(CharSequence text) {
        if (getParentActivity() == null) {
            return;
        }
        BulletinFactory.of(this).createErrorBulletin(text).show();
    }
}
