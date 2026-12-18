package tw.nekomimi.nekogram.stickers;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.R;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.StickersAlert;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Global sticker and pack search, ported from the plugin's global search sheet.
 */
public class StickerPackSearchActivity extends BaseFragment {

    private static final Pattern LINK_PATTERN = Pattern.compile("(?:https?://)?t\\.me/(?:addstickers|addemoji)/([a-zA-Z0-9_]+)");
    private static final Pattern SHORT_NAME_PATTERN = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]{1,63}");

    private UniversalRecyclerView listView;
    private String query;
    private boolean searching;
    private int searchGeneration;
    private int pendingRequests;

    private final ArrayList<TLRPC.StickerSetCovered> stickerPacks = new ArrayList<>();
    private final ArrayList<TLRPC.StickerSetCovered> emojiPacks = new ArrayList<>();
    private final ArrayList<TLRPC.Document> stickers = new ArrayList<>();
    private String linkShortName;

    private final Runnable searchRunnable = this::performSearch;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(getString(R.string.HihigramStickerGlobalSearch));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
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
                        clearResults();
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        String text = editText.getText().toString().trim();
                        query = text.isEmpty() ? null : text;
                        AndroidUtilities.cancelRunOnUIThread(searchRunnable);
                        if (query == null) {
                            clearResults();
                        } else {
                            AndroidUtilities.runOnUIThread(searchRunnable, 350);
                        }
                    }
                });
        searchItem.setSearchFieldHint(getString(R.string.HihigramStickerSearchHint));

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

    private void clearResults() {
        searchGeneration++;
        searching = false;
        stickerPacks.clear();
        emojiPacks.clear();
        stickers.clear();
        linkShortName = null;
        notifyList();
    }

    private void notifyList() {
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    private void performSearch() {
        if (query == null) {
            return;
        }
        final String text = query;
        final int generation = ++searchGeneration;
        searching = true;
        pendingRequests = 3;
        stickerPacks.clear();
        emojiPacks.clear();
        stickers.clear();
        linkShortName = extractShortName(text);
        notifyList();

        MediaDataController controller = MediaDataController.getInstance(currentAccount);
        controller.searchStickerSets(false, text, sets -> {
            if (generation != searchGeneration) {
                return;
            }
            stickerPacks.addAll(sets);
            requestDone();
        });
        controller.searchStickerSets(true, text, sets -> {
            if (generation != searchGeneration) {
                return;
            }
            emojiPacks.addAll(sets);
            requestDone();
        });
        controller.searchStickers(false, Locale.getDefault().getLanguage(), text, documents -> {
            if (generation != searchGeneration) {
                return;
            }
            stickers.addAll(documents);
            requestDone();
        });
    }

    private void requestDone() {
        pendingRequests--;
        if (pendingRequests <= 0) {
            searching = false;
            notifyList();
        }
    }

    private String extractShortName(String text) {
        if (TextUtils.isEmpty(text)) {
            return null;
        }
        Matcher link = LINK_PATTERN.matcher(text.trim());
        if (link.find()) {
            return link.group(1);
        }
        String trimmed = text.trim();
        if (SHORT_NAME_PATTERN.matcher(trimmed).matches()) {
            return trimmed;
        }
        return null;
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (query == null) {
            items.add(UItem.asShadow(getString(R.string.HihigramStickerSearchHint)));
            return;
        }
        if (linkShortName != null) {
            items.add(UItem.asHeader(getString(R.string.HihigramStickerOpenByLink)));
            items.add(UItem.asButton(5000, R.drawable.msg_link, "/" + linkShortName));
        }
        if (searching && stickerPacks.isEmpty() && emojiPacks.isEmpty() && stickers.isEmpty()) {
            items.add(UItem.asShadow(getString(R.string.HihigramStickerSearching)));
            return;
        }
        boolean empty = stickerPacks.isEmpty() && emojiPacks.isEmpty() && stickers.isEmpty();
        if (empty && !searching) {
            items.add(UItem.asShadow(getString(R.string.HihigramStickerNothingFound)));
            return;
        }
        if (!stickerPacks.isEmpty()) {
            items.add(UItem.asHeader(getString(R.string.HihigramStickerFoundPacks)));
            for (int i = 0; i < stickerPacks.size(); i++) {
                TLRPC.StickerSetCovered covered = stickerPacks.get(i);
                items.add(UItem.asButton(1000 + i, R.drawable.msg_sticker, covered.set.title,
                        LocaleController.formatPluralStringComma("Stickers", covered.set.count)));
            }
        }
        if (!emojiPacks.isEmpty()) {
            items.add(UItem.asHeader(getString(R.string.HihigramStickerFoundEmojiPacks)));
            for (int i = 0; i < emojiPacks.size(); i++) {
                TLRPC.StickerSetCovered covered = emojiPacks.get(i);
                items.add(UItem.asButton(2000 + i, R.drawable.msg_emoji_smiles, covered.set.title,
                        LocaleController.formatPluralStringComma("Stickers", covered.set.count)));
            }
        }
        if (!stickers.isEmpty()) {
            items.add(UItem.asHeader(getString(R.string.HihigramStickerFoundStickers)));
            for (int i = 0; i < stickers.size(); i++) {
                TLRPC.Document document = stickers.get(i);
                String emoji = StickerPackUtils.getEmojiForDocument(document, StickerPackPrefs.defaultEmoji());
                items.add(UItem.asStickerButton(3000 + i, emoji, document));
            }
        }
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == 5000 && linkShortName != null) {
            openByLink(linkShortName);
            return;
        }
        if (item.id >= 1000 && item.id < 2000) {
            int index = item.id - 1000;
            if (index < stickerPacks.size()) {
                openPack(stickerPacks.get(index).set);
            }
            return;
        }
        if (item.id >= 2000 && item.id < 3000) {
            int index = item.id - 2000;
            if (index < emojiPacks.size()) {
                openPack(emojiPacks.get(index).set);
            }
            return;
        }
        if (item.id >= 3000) {
            int index = item.id - 3000;
            if (index < stickers.size()) {
                showStickerActions(stickers.get(index));
            }
        }
    }

    private void openPack(TLRPC.StickerSet set) {
        if (getParentActivity() == null) {
            return;
        }
        StickersAlert alert = new StickersAlert(getParentActivity(), this,
                MediaDataController.getInputStickerSet(set), null, null, resourceProvider, true);
        alert.show();
    }

    private void openByLink(String shortName) {
        TLRPC.TL_inputStickerSetShortName input = new TLRPC.TL_inputStickerSetShortName();
        input.short_name = shortName;
        TLRPC.TL_messages_getStickerSet req = new TLRPC.TL_messages_getStickerSet();
        req.stickerset = input;
        req.hash = 0;
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.TL_messages_stickerSet && ((TLRPC.TL_messages_stickerSet) response).set != null) {
                TLRPC.TL_messages_stickerSet set = (TLRPC.TL_messages_stickerSet) response;
                MediaDataController.getInstance(currentAccount).putStickerSet(set);
                if (getParentActivity() != null) {
                    StickersAlert alert = new StickersAlert(getParentActivity(), this,
                            MediaDataController.getInputStickerSet(set.set), set, null, resourceProvider, false);
                    alert.show();
                }
            } else {
                BulletinFactory.of(this).createErrorBulletin(getString(R.string.HihigramStickerPackNotFound)).show();
            }
        }));
    }

    private void showStickerActions(TLRPC.Document document) {
        String emoji = StickerPackUtils.getEmojiForDocument(document, StickerPackPrefs.defaultEmoji());
        StickerPackDialogs.showItems(this, emoji, new CharSequence[]{
                getString(R.string.HihigramStickerAddToPack),
                getString(R.string.HihigramStickerCopyEmoji)
        }, which -> {
            if (which == 0) {
                pickPackThenAdd(document, emoji);
            } else if (AndroidUtilities.addToClipboard(emoji)) {
                BulletinFactory.of(this).createCopyBulletin(getString(R.string.HihigramStickerEmojiCopied)).show();
            }
        });
    }

    private void pickPackThenAdd(TLRPC.Document document, String emoji) {
        ArrayList<TLRPC.StickerSetCovered> packs = StickerPackUtils.getCachedMyPacks();
        if (packs.isEmpty()) {
            StickerPackUtils.fetchMyPacks(currentAccount, (sets, error) -> {
                if (sets == null || sets.isEmpty()) {
                    BulletinFactory.of(this).createErrorBulletin(getString(R.string.HihigramStickerNoPacks)).show();
                } else {
                    showPackPicker(document, emoji, sets);
                }
            });
            return;
        }
        showPackPicker(document, emoji, packs);
    }

    private void showPackPicker(TLRPC.Document document, String emoji, ArrayList<TLRPC.StickerSetCovered> packs) {
        boolean customEmoji = StickerPackUtils.isCustomEmojiDocument(document);
        ArrayList<TLRPC.StickerSetCovered> candidates = new ArrayList<>();
        for (TLRPC.StickerSetCovered covered : packs) {
            if (covered.set != null && (!customEmoji || covered.set.emojis)) {
                candidates.add(covered);
            }
        }
        if (candidates.isEmpty()) {
            BulletinFactory.of(this).createErrorBulletin(getString(customEmoji
                    ? R.string.HihigramStickerNoEmojiPacks
                    : R.string.HihigramStickerNoPacks)).show();
            return;
        }
        CharSequence[] titles = new CharSequence[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            titles[i] = candidates.get(i).set.title;
        }
        StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerAddToPack), titles, which -> {
            if (which >= 0 && which < candidates.size()) {
                addStickerToPack(candidates.get(which).set, document, emoji);
            }
        });
    }

    private void addStickerToPack(TLRPC.StickerSet set, TLRPC.Document document, String emoji) {
        if (set.count >= StickerPackUtils.getPackLimit(set)) {
            BulletinFactory.of(this).createErrorBulletin(
                    LocaleController.formatString(R.string.HihigramStickerPackFull, StickerPackUtils.getPackLimit(set))).show();
            return;
        }
        final StickerPackDialogs.Progress progress = StickerPackDialogs.showProgress(this, getString(R.string.HihigramStickerAdding));
        TLRPC.TL_stickers_addStickerToSet req = new TLRPC.TL_stickers_addStickerToSet();
        req.stickerset = MediaDataController.getInputStickerSet(set);
        req.sticker = MediaDataController.getInputStickerSetItem(document, emoji);
        ConnectionsManager.getInstance(currentAccount).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (progress != null) {
                progress.dismiss();
            }
            if (response instanceof TLRPC.TL_messages_stickerSet) {
                TLRPC.TL_messages_stickerSet updated = (TLRPC.TL_messages_stickerSet) response;
                MediaDataController.getInstance(currentAccount).putStickerSet(updated);
                StickerPackUtils.invalidateMyPacks();
                BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check,
                        LocaleController.formatString(R.string.HihigramStickerAddedToPack, set.title)).show();
            } else {
                BulletinFactory.of(this).createErrorBulletin(
                        LocaleController.formatString(R.string.HihigramStickerAddError, error != null ? error.text : "unknown")).show();
            }
        }));
    }
}
