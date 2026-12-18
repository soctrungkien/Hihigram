package tw.nekomimi.nekogram.stickers;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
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
import java.util.List;

/**
 * Native sticker pack manager (ported from the Sticker Pack Manager plugin):
 * browse, create, import, clone, rename and delete your sticker and emoji packs.
 * Original plugin idea by @palas_si.
 */
public class StickerPackManagerActivity extends BaseFragment {

    private static final int MENU_CREATE = 1;
    private static final int MENU_REFRESH = 2;

    private UniversalRecyclerView listView;
    private final ArrayList<TLRPC.TL_messages_stickerSet> imageSets = new ArrayList<>();
    private final ArrayList<TLRPC.TL_messages_stickerSet> emojiSets = new ArrayList<>();
    private final ArrayList<TLRPC.StickerSetCovered> foundSets = new ArrayList<>();
    private String query;

    @Override
    public boolean onFragmentCreate() {
        loadSets();
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.HihigramStickerManager));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == MENU_CREATE) {
                    showCreateDialog(context);
                } else if (id == MENU_REFRESH) {
                    loadSets();
                    if (listView != null) {
                        listView.adapter.update(true);
                    }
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
                        foundSets.clear();
                        if (listView != null) {
                            listView.adapter.update(true);
                        }
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        String text = editText.getText().toString().trim();
                        query = text.isEmpty() ? null : text;
                        if (query != null) {
                            searchSets(query);
                        } else {
                            foundSets.clear();
                            if (listView != null) {
                                listView.adapter.update(true);
                            }
                        }
                    }
                });
        searchItem.setSearchFieldHint(LocaleController.getString(R.string.Search));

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
        return fragmentView;
    }

    private void loadSets() {
        imageSets.clear();
        emojiSets.clear();
        imageSets.addAll(MediaDataController.getInstance(currentAccount).getStickerSets(MediaDataController.TYPE_IMAGE));
        emojiSets.addAll(MediaDataController.getInstance(currentAccount).getStickerSets(MediaDataController.TYPE_EMOJI));
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (query == null) {
            items.add(UItem.asShadow(LocaleController.getString(R.string.HihigramStickerManagerInfo)));
        }
        if (query != null) {
            items.add(UItem.asHeader(LocaleController.getString(R.string.Search)));
            if (foundSets.isEmpty()) {
                items.add(UItem.asShadow(LocaleController.getString(R.string.NoResult)));
            }
            for (int i = 0; i < foundSets.size(); i++) {
                TLRPC.StickerSetCovered covered = foundSets.get(i);
                TLRPC.StickerSet set = covered.set;
                String name = set == null ? "" : set.title;
                String info = set == null ? "" : LocaleController.formatPluralStringComma("Stickers", set.count);
                items.add(UItem.asButton(10_000 + i, R.drawable.msg_sticker, name, info));
            }
            return;
        }
        if (!imageSets.isEmpty()) {
            items.add(UItem.asHeader(LocaleController.getString(R.string.StickersName)));
            for (int i = 0; i < imageSets.size(); i++) {
                TLRPC.TL_messages_stickerSet set = imageSets.get(i);
                items.add(UItem.asButton(i, R.drawable.msg_sticker, set.set.title,
                        LocaleController.formatPluralStringComma("Stickers", set.documents.size())));
            }
        }
        if (!emojiSets.isEmpty()) {
            items.add(UItem.asHeader(LocaleController.getString(R.string.Emoji)));
            for (int i = 0; i < emojiSets.size(); i++) {
                TLRPC.TL_messages_stickerSet set = emojiSets.get(i);
                items.add(UItem.asButton(100_000 + i, R.drawable.msg_emoji_smiles, set.set.title,
                        LocaleController.formatPluralStringComma("Stickers", set.documents.size())));
            }
        }
        if (imageSets.isEmpty() && emojiSets.isEmpty()) {
            items.add(UItem.asShadow(LocaleController.getString(R.string.NoResult)));
        }
        // Small credit, only on the Sticker Pack Manager screen.
        items.add(UItem.asShadow(LocaleController.getString(R.string.HihigramStickerManagerCredit)));
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id >= 10_000) {
            int index = item.id - 10_000;
            if (index >= 0 && index < foundSets.size()) {
                openCovered(foundSets.get(index));
            }
            return;
        }
        if (item.id >= 100_000) {
            int index = item.id - 100_000;
            if (index >= 0 && index < emojiSets.size()) {
                openSet(emojiSets.get(index));
            }
            return;
        }
        if (item.id >= 0 && item.id < imageSets.size()) {
            openSet(imageSets.get(item.id));
        }
    }

    private boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id < 0 || item.id >= 100_000) {
            return false;
        }
        TLRPC.TL_messages_stickerSet set = item.id >= 100_000
                ? (item.id - 100_000 < emojiSets.size() ? emojiSets.get(item.id - 100_000) : null)
                : (item.id < imageSets.size() ? imageSets.get(item.id) : null);
        if (set == null) {
            return false;
        }
        showPackOptions(set, view);
        return true;
    }

    private void openSet(TLRPC.TL_messages_stickerSet set) {
        if (getParentActivity() == null || set == null) {
            return;
        }
        StickersAlert alert = new StickersAlert(getParentActivity(), this,
                MediaDataController.getInputStickerSet(set.set), set, null, resourceProvider, false);
        alert.show();
    }

    private void openCovered(TLRPC.StickerSetCovered covered) {
        if (getParentActivity() == null || covered == null || covered.set == null) {
            return;
        }
        StickersAlert alert = new StickersAlert(getParentActivity(), this,
                MediaDataController.getInputStickerSet(covered.set), null, null, resourceProvider, true);
        alert.show();
    }

    private void searchSets(String text) {
        TLRPC.TL_messages_searchStickerSets req = new TLRPC.TL_messages_searchStickerSets();
        req.q = text;
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.TL_messages_foundStickerSets) {
                foundSets.clear();
                for (TLRPC.StickerSetCovered covered : ((TLRPC.TL_messages_foundStickerSets) response).sets) {
                    foundSets.add(covered);
                }
                if (listView != null) {
                    listView.adapter.update(true);
                }
            }
        }));
    }

    private void showPackOptions(TLRPC.TL_messages_stickerSet set, View anchor) {
        if (getParentActivity() == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(set.set.title);
        CharSequence[] entries = new CharSequence[]{
                LocaleController.getString(R.string.StickersAddSticker),
                LocaleController.getString(R.string.Rename),
                LocaleController.getString(R.string.CopyLink),
                LocaleController.getString(R.string.CloneStickerPack),
                LocaleController.getString(R.string.Delete)
        };
        builder.setItems(entries, (dialog, which) -> {
            dialog.dismiss();
            if (which == 0) {
                StickersDialogs.showAddStickerDialog(set, anchor, this, resourceProvider);
            } else if (which == 1) {
                StickersDialogs.showNameEditorDialog(set.set, resourceProvider, getParentActivity(), (name, done) -> {
                    TLRPC.TL_stickers_renameStickerSet req = new TLRPC.TL_stickers_renameStickerSet();
                    req.stickerset = MediaDataController.getInputStickerSet(set.set);
                    req.title = name.toString();
                    ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                        if (done != null) {
                            done.run(error == null);
                        }
                        if (error == null) {
                            set.set.title = name.toString();
                            if (listView != null) {
                                listView.adapter.update(true);
                            }
                        } else {
                            BulletinFactory.of(this).createErrorBulletin(error.text).show();
                        }
                    }));
                });
            } else if (which == 2) {
                String link = (set.set.emojis ? "https://t.me/addemoji/" : "https://t.me/addstickers/") + set.set.short_name;
                if (AndroidUtilities.addToClipboard(link)) {
                    BulletinFactory.of(this).createCopyBulletin(LocaleController.getString(R.string.TextCopied)).show();
                }
            } else if (which == 3) {
                clonePack(set);
            } else if (which == 4) {
                StickersDialogs.showDeleteForEveryOneDialog(set.set, resourceProvider, getParentActivity(), () -> {
                    MediaDataController.getInstance(currentAccount).toggleStickerSet(null, set, 2, null, false, false);
                });
            }
        });
        showDialog(builder.create());
    }

    private void clonePack(TLRPC.TL_messages_stickerSet set) {
        AlertDialog progress = new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progress.show();
        TLRPC.TL_stickers_createStickerSet req = new TLRPC.TL_stickers_createStickerSet();
        req.user_id = new TLRPC.TL_inputUserSelf();
        req.title = set.set.title + " (copy)";
        req.short_name = "";
        req.emojis = set.set.emojis;
        req.masks = set.set.masks;
        for (TLRPC.Document document : set.documents) {
            String emoji = MessageObject.findAnimatedEmojiEmoticon(document, "\uD83D\uDE00", currentAccount);
            req.stickers.add(MediaDataController.getInputStickerSetItem(document, TextUtils.isEmpty(emoji) ? "\uD83D\uDE00" : emoji));
        }
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            progress.dismiss();
            if (response instanceof TLRPC.TL_messages_stickerSet) {
                TLRPC.TL_messages_stickerSet created = (TLRPC.TL_messages_stickerSet) response;
                MediaDataController.getInstance(currentAccount).putStickerSet(created);
                MediaDataController.getInstance(currentAccount).toggleStickerSet(null, created, 2, null, false, false);
                loadSets();
                if (listView != null) {
                    listView.adapter.update(true);
                }
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, LocaleController.getString(R.string.StickerPackCloned)).show();
            } else {
                BulletinFactory.of(this).createErrorBulletin(error != null ? error.text : "Error").show();
            }
        }));
    }

    private void showCreateDialog(Context context) {
        if (getParentActivity() == null) {
            return;
        }
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(4), AndroidUtilities.dp(20), 0);

        EditText titleField = new EditText(context);
        titleField.setHint(LocaleController.getString(R.string.StickerPackName));
        titleField.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider));
        titleField.setHintTextColor(Theme.getColor(Theme.key_dialogTextHint, resourceProvider));
        container.addView(titleField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));

        EditText shortNameField = new EditText(context);
        shortNameField.setHint(LocaleController.getString(R.string.StickerPackShortName));
        shortNameField.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider));
        shortNameField.setHintTextColor(Theme.getColor(Theme.key_dialogTextHint, resourceProvider));
        container.addView(shortNameField, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));

        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider);
        builder.setTitle(LocaleController.getString(R.string.StickerPackCreate));
        builder.setView(container);
        builder.setPositiveButton(LocaleController.getString(R.string.StickersCreate), (dialog, which) -> {
            String title = titleField.getText().toString().trim();
            String shortName = shortNameField.getText().toString().trim();
            if (TextUtils.isEmpty(title) || TextUtils.isEmpty(shortName)) {
                return;
            }
            pickStickers(title, shortName);
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    /** Picks the first stickers; the pack is created from them through the existing import pipeline. */
    private void pickStickers(String title, String shortName) {
        DocumentSelectActivity fragment = new DocumentSelectActivity(false);
        fragment.setMaxSelectedFiles(50);
        fragment.setAllowPhoto(true);
        fragment.setDelegate(new DocumentSelectActivity.DocumentSelectActivityDelegate() {
            @Override
            public void didSelectFiles(DocumentSelectActivity activity, ArrayList<String> files, String caption, boolean notify, int scheduleDate) {
                activity.finishFragment();
                importFiles(title, shortName, files);
            }

            @Override
            public void didSelectPhotos(ArrayList<SendMessagesHelper.SendingMediaInfo> photos, boolean notify, int scheduleDate) {
                ArrayList<String> files = new ArrayList<>();
                if (photos != null) {
                    for (SendMessagesHelper.SendingMediaInfo info : photos) {
                        if (info != null && !TextUtils.isEmpty(info.path)) {
                            files.add(info.path);
                        }
                    }
                }
                importFiles(title, shortName, files);
            }

            @Override
            public void startDocumentSelectActivity() {
            }
        });
        presentFragment(fragment);
    }

    private void importFiles(String title, String shortName, ArrayList<String> files) {
        if (files == null || files.isEmpty()) {
            return;
        }
        ArrayList<SendMessagesHelper.ImportingSticker> stickers = new ArrayList<>();
        for (String path : files) {
            SendMessagesHelper.ImportingSticker sticker = new SendMessagesHelper.ImportingSticker();
            sticker.path = path;
            sticker.emoji = "\uD83D\uDE00";
            stickers.add(sticker);
        }
        SendMessagesHelper.getInstance(currentAccount).prepareImportStickers(title, shortName, "Hihigram", stickers, result -> {
            if (result == null) {
                BulletinFactory.of(StickerPackManagerActivity.this).createErrorBulletin(LocaleController.getString(R.string.UnknownError)).show();
            } else {
                BulletinFactory.of(StickerPackManagerActivity.this).createSimpleBulletin(R.raw.contact_check, LocaleController.getString(R.string.StickersImporting)).show();
            }
        });
    }
}
