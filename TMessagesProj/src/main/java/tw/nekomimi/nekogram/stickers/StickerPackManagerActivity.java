package tw.nekomimi.nekogram.stickers;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;

/**
 * Native Sticker Pack Manager settings hub, ported from the
 * "Sticker Pack Manager" plugin by @palas_si.
 */
public class StickerPackManagerActivity extends BaseFragment {

    private static final int ID_OPEN_MANAGER = 1;
    private static final int ID_CREATE_PACK = 2;
    private static final int ID_GLOBAL_SEARCH = 3;
    private static final int ID_BULK_ADD = 4;

    private static final int ID_AUTO_EMOJI = 10;
    private static final int ID_FALLBACK_EMOJI = 11;
    private static final int ID_PICKER_MODE = 12;
    private static final int ID_VIDEO_LONG_MODE = 13;

    private static final int ID_RECENT_FIRST = 30;
    private static final int ID_SKIP_DUPLICATES = 31;
    private static final int ID_AUTO_REFRESH = 32;
    private static final int ID_CLEAR_CACHE = 33;

    private UniversalRecyclerView listView;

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

    @Override
    public void onResume() {
        super.onResume();
        updateList();
    }

    private void updateList() {
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.HihigramStickerSectionQuickActions)));
        UItem openManager = actionItem(ID_OPEN_MANAGER, R.drawable.msg_sticker,
                R.string.HihigramStickerOpenManager, R.string.HihigramStickerOpenManagerInfo);
        openManager.accent = true;
        items.add(openManager);
        items.add(actionItem(ID_CREATE_PACK, R.drawable.msg_add,
                R.string.HihigramStickerCreatePack, R.string.HihigramStickerCreatePackInfo));
        items.add(actionItem(ID_GLOBAL_SEARCH, R.drawable.msg_search,
                R.string.HihigramStickerGlobalSearch, R.string.HihigramStickerGlobalSearchInfo));
        items.add(actionItem(ID_BULK_ADD, R.drawable.msg_gallery,
                R.string.HihigramStickerBulkAdd, R.string.HihigramStickerBulkAddInfo));

        items.add(UItem.asShadow(""));

        items.add(UItem.asHeader(getString(R.string.HihigramStickerSectionGeneral)));
        items.add(switchItem(ID_AUTO_EMOJI, R.drawable.msg_emoji_smiles,
                R.string.HihigramStickerAutoEmoji, R.string.HihigramStickerAutoEmojiInfo,
                StickerPackPrefs.autoEmoji()));
        items.add(UItem.asButton(ID_FALLBACK_EMOJI, R.drawable.msg_emoji_smiles,
                getString(R.string.HihigramStickerFallbackEmoji), StickerPackPrefs.defaultEmoji()));
        items.add(UItem.asButton(ID_PICKER_MODE, R.drawable.msg_gallery,
                getString(R.string.HihigramStickerPhotoSelection), pickerModeLabel(StickerPackPrefs.pickerMode())));
        items.add(UItem.asButton(ID_VIDEO_LONG_MODE, R.drawable.msg_speed,
                getString(R.string.HihigramStickerLongVideo), videoLongModeLabel(StickerPackPrefs.videoLongMode())));

        items.add(UItem.asShadow(""));

        items.add(UItem.asHeader(getString(R.string.HihigramStickerSectionCache)));
        items.add(switchItem(ID_RECENT_FIRST, R.drawable.msg_pin,
                R.string.HihigramStickerRecentFirst, R.string.HihigramStickerRecentFirstInfo,
                StickerPackPrefs.recentFirst()));
        items.add(switchItem(ID_SKIP_DUPLICATES, R.drawable.msg_photos,
                R.string.HihigramStickerSkipDuplicates, R.string.HihigramStickerSkipDuplicatesInfo,
                StickerPackPrefs.skipDuplicates()));
        items.add(switchItem(ID_AUTO_REFRESH, R.drawable.msg_retry,
                R.string.HihigramStickerAutoRefresh, R.string.HihigramStickerAutoRefreshInfo,
                StickerPackPrefs.autoRefreshCache()));
        UItem clearCache = UItem.asButton(ID_CLEAR_CACHE, R.drawable.msg_delete,
                getString(R.string.HihigramStickerClearCache));
        clearCache.subtext = cacheSubtext();
        items.add(clearCache);

        items.add(UItem.asShadow(getString(R.string.HihigramStickerManagerCredit)));
    }

    private UItem actionItem(int id, int iconResId, int textResId, int subtextResId) {
        UItem item = UItem.asButton(id, iconResId, getString(textResId));
        item.subtext = getString(subtextResId);
        return item;
    }

    private UItem switchItem(int id, int iconResId, int textResId, int subtextResId, boolean checked) {
        UItem item = new UItem(UniversalAdapter.VIEW_TYPE_ICON_TEXT_CHECK, false);
        item.id = id;
        item.iconResId = iconResId;
        item.text = getString(textResId);
        item.subtext = getString(subtextResId);
        item.checked = checked;
        return item;
    }

    private String cacheSubtext() {
        long sizeKb = Math.round(StickerPackPrefs.cacheSize() / 1024.0);
        return LocaleController.formatString(R.string.HihigramStickerCacheInfo, sizeKb, StickerPackPrefs.recentCount(), StickerPackPrefs.documentCount());
    }

    private String pickerModeLabel(int mode) {
        switch (mode) {
            case StickerPackPrefs.PICKER_DEVICE:
                return getString(R.string.HihigramStickerPickerDevice);
            case StickerPackPrefs.PICKER_FILES:
                return getString(R.string.HihigramStickerPickerFiles);
            case StickerPackPrefs.PICKER_TELEGRAM:
            default:
                return getString(R.string.HihigramStickerPickerTelegram);
        }
    }

    private String videoLongModeLabel(int mode) {
        switch (mode) {
            case 1:
                return getString(R.string.HihigramStickerLongVideoSpeed);
            case 2:
                return getString(R.string.HihigramStickerLongVideoAsk);
            case 0:
            default:
                return getString(R.string.HihigramStickerLongVideoTrim);
        }
    }

    private void applySwitch(UItem item, View view, boolean checked) {
        item.checked = checked;
        if (view instanceof org.telegram.ui.Cells.NotificationsCheckCell) {
            ((org.telegram.ui.Cells.NotificationsCheckCell) view).setChecked(checked);
        }
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_OPEN_MANAGER:
                presentFragment(new StickerPacksActivity());
                break;
            case ID_CREATE_PACK:
                presentFragment(new StickerPackCreateActivity());
                break;
            case ID_GLOBAL_SEARCH:
                presentFragment(new StickerPackSearchActivity());
                break;
            case ID_BULK_ADD:
                presentFragment(StickerPacksActivity.forBulkAdd());
                break;
            case ID_AUTO_EMOJI:
                StickerPackPrefs.setAutoEmoji(!StickerPackPrefs.autoEmoji());
                applySwitch(item, view, StickerPackPrefs.autoEmoji());
                break;
            case ID_FALLBACK_EMOJI:
                StickerPackDialogs.showTextInput(this,
                        getString(R.string.HihigramStickerFallbackEmoji),
                        getString(R.string.EnterValue),
                        getString(R.string.HihigramStickerFallbackEmojiInfo),
                        StickerPackPrefs.defaultEmoji(),
                        value -> {
                            StickerPackPrefs.setDefaultEmoji(value);
                            updateList();
                        });
                break;
            case ID_PICKER_MODE:
                StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerPhotoSelection),
                        new CharSequence[]{
                                getString(R.string.HihigramStickerPickerTelegram),
                                getString(R.string.HihigramStickerPickerDevice),
                                getString(R.string.HihigramStickerPickerFiles)
                        }, StickerPackPrefs.pickerMode(), which -> {
                            StickerPackPrefs.setPickerMode(which);
                            updateList();
                        });
                break;
            case ID_VIDEO_LONG_MODE:
                StickerPackDialogs.showItems(this, getString(R.string.HihigramStickerLongVideo),
                        new CharSequence[]{
                                getString(R.string.HihigramStickerLongVideoTrim),
                                getString(R.string.HihigramStickerLongVideoSpeed),
                                getString(R.string.HihigramStickerLongVideoAsk)
                        }, StickerPackPrefs.videoLongMode(), which -> {
                            StickerPackPrefs.setVideoLongMode(which);
                            updateList();
                        });
                break;
            case ID_RECENT_FIRST:
                StickerPackPrefs.setRecentFirst(!StickerPackPrefs.recentFirst());
                applySwitch(item, view, StickerPackPrefs.recentFirst());
                break;
            case ID_SKIP_DUPLICATES:
                StickerPackPrefs.setSkipDuplicates(!StickerPackPrefs.skipDuplicates());
                applySwitch(item, view, StickerPackPrefs.skipDuplicates());
                break;
            case ID_AUTO_REFRESH:
                StickerPackPrefs.setAutoRefreshCache(!StickerPackPrefs.autoRefreshCache());
                applySwitch(item, view, StickerPackPrefs.autoRefreshCache());
                break;
            case ID_CLEAR_CACHE:
                StickerPackPrefs.clearCache();
                StickerPackUtils.invalidateMyPacks();
                updateList();
                if (view != null) {
                    org.telegram.ui.Components.BulletinFactory.of(this)
                            .createSimpleBulletin(R.raw.info, getString(R.string.HihigramStickerCacheCleared))
                            .show();
                }
                break;
            default:
                break;
        }
    }
}
