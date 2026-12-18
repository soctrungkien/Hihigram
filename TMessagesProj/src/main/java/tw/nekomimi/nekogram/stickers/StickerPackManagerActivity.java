package tw.nekomimi.nekogram.stickers;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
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

    private static final int ID_COMMANDS_ENABLED = 20;
    private static final int ID_COMMAND_PREFIX = 21;
    private static final int ID_COMMAND_HELP = 22;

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
        items.add(UItem.asShadow(getString(R.string.HihigramStickerManagerInfo)));

        items.add(UItem.asHeader(getString(R.string.HihigramStickerSectionQuickActions)));
        items.add(UItem.asButton(ID_OPEN_MANAGER, R.drawable.msg_sticker,
                getString(R.string.HihigramStickerOpenManager), getString(R.string.HihigramStickerOpenManagerInfo)));
        items.add(UItem.asButton(ID_CREATE_PACK, R.drawable.msg_add,
                getString(R.string.HihigramStickerCreatePack), getString(R.string.HihigramStickerCreatePackInfo)));
        items.add(UItem.asButton(ID_GLOBAL_SEARCH, R.drawable.msg_search,
                getString(R.string.HihigramStickerGlobalSearch), getString(R.string.HihigramStickerGlobalSearchInfo)));
        items.add(UItem.asButton(ID_BULK_ADD, R.drawable.msg_gallery,
                getString(R.string.HihigramStickerBulkAdd), getString(R.string.HihigramStickerBulkAddInfo)));

        items.add(UItem.asHeader(getString(R.string.HihigramStickerSectionGeneral)));

        UItem autoEmoji = UItem.asSwitch(ID_AUTO_EMOJI, getString(R.string.HihigramStickerAutoEmoji));
        autoEmoji.checked = StickerPackPrefs.autoEmoji();
        items.add(autoEmoji);
        items.add(UItem.asShadow(getString(R.string.HihigramStickerAutoEmojiInfo)));

        items.add(UItem.asButton(ID_FALLBACK_EMOJI, R.drawable.msg_emoji_recent,
                getString(R.string.HihigramStickerFallbackEmoji), StickerPackPrefs.defaultEmoji()));
        items.add(UItem.asShadow(getString(R.string.HihigramStickerFallbackEmojiInfo)));

        items.add(UItem.asButton(ID_PICKER_MODE, R.drawable.msg_gallery,
                getString(R.string.HihigramStickerPhotoSelection), pickerModeLabel(StickerPackPrefs.pickerMode())));

        items.add(UItem.asButton(ID_VIDEO_LONG_MODE, R.drawable.msg_speed,
                getString(R.string.HihigramStickerLongVideo), videoLongModeLabel(StickerPackPrefs.videoLongMode())));

        items.add(UItem.asHeader(getString(R.string.HihigramStickerSectionCommands)));

        UItem commands = UItem.asSwitch(ID_COMMANDS_ENABLED, getString(R.string.HihigramStickerEnableCommands));
        commands.checked = StickerPackPrefs.commandsEnabled();
        items.add(commands);
        items.add(UItem.asShadow(getString(R.string.HihigramStickerEnableCommandsInfo)));

        items.add(UItem.asButton(ID_COMMAND_PREFIX, R.drawable.msg_edit,
                getString(R.string.HihigramStickerCommandPrefix), StickerPackPrefs.commandPrefix()));
        items.add(UItem.asButton(ID_COMMAND_HELP, R.drawable.msg_bot,
                getString(R.string.HihigramStickerCommandHelp), getString(R.string.HihigramStickerCommandHelpInfo)));

        items.add(UItem.asHeader(getString(R.string.HihigramStickerSectionCache)));

        UItem recent = UItem.asSwitch(ID_RECENT_FIRST, getString(R.string.HihigramStickerRecentFirst));
        recent.checked = StickerPackPrefs.recentFirst();
        items.add(recent);
        items.add(UItem.asShadow(getString(R.string.HihigramStickerRecentFirstInfo)));

        UItem duplicates = UItem.asSwitch(ID_SKIP_DUPLICATES, getString(R.string.HihigramStickerSkipDuplicates));
        duplicates.checked = StickerPackPrefs.skipDuplicates();
        items.add(duplicates);
        items.add(UItem.asShadow(getString(R.string.HihigramStickerSkipDuplicatesInfo)));

        UItem refresh = UItem.asSwitch(ID_AUTO_REFRESH, getString(R.string.HihigramStickerAutoRefresh));
        refresh.checked = StickerPackPrefs.autoRefreshCache();
        items.add(refresh);
        items.add(UItem.asShadow(getString(R.string.HihigramStickerAutoRefreshInfo)));

        items.add(UItem.asButton(ID_CLEAR_CACHE, R.drawable.msg_delete,
                getString(R.string.HihigramStickerClearCache), cacheSubtext()));

        items.add(UItem.asShadow(getString(R.string.HihigramStickerManagerCredit)));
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
                updateList();
                break;
            case ID_FALLBACK_EMOJI:
                StickerPackDialogs.showTextInput(this,
                        getString(R.string.HihigramStickerFallbackEmoji),
                        getString(R.string.HihigramStickerEmojiHint),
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
                        }, which -> {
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
                        }, which -> {
                            StickerPackPrefs.setVideoLongMode(which);
                            updateList();
                        });
                break;
            case ID_COMMANDS_ENABLED:
                StickerPackPrefs.setCommandsEnabled(!StickerPackPrefs.commandsEnabled());
                updateList();
                break;
            case ID_COMMAND_PREFIX:
                StickerPackDialogs.showTextInput(this,
                        getString(R.string.HihigramStickerCommandPrefix),
                        ".spm",
                        StickerPackPrefs.commandPrefix(),
                        value -> {
                            StickerPackPrefs.setCommandPrefix(value);
                            updateList();
                        });
                break;
            case ID_COMMAND_HELP:
                showCommandsHelp();
                break;
            case ID_RECENT_FIRST:
                StickerPackPrefs.setRecentFirst(!StickerPackPrefs.recentFirst());
                updateList();
                break;
            case ID_SKIP_DUPLICATES:
                StickerPackPrefs.setSkipDuplicates(!StickerPackPrefs.skipDuplicates());
                updateList();
                break;
            case ID_AUTO_REFRESH:
                StickerPackPrefs.setAutoRefreshCache(!StickerPackPrefs.autoRefreshCache());
                updateList();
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

    private void showCommandsHelp() {
        if (getParentActivity() == null) {
            return;
        }
        String prefix = StickerPackPrefs.commandPrefix();
        String message = LocaleController.formatString(R.string.HihigramStickerCommandsHelpBody, prefix);
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), resourceProvider)
                .setTitle(getString(R.string.HihigramStickerCommandsHelpTitle))
                .setMessage(message)
                .setPositiveButton(getString(R.string.GotIt), null);
        showDialog(builder.create());
    }
}
