package tw.nekomimi.nekogram.helpers;

import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.ui.ProfileActivity.sendLogs;

import android.app.Activity;
import android.net.Uri;
import android.text.TextUtils;

import com.exteragram.messenger.ai.ui.activities.AiPreferencesActivity;
import com.exteragram.messenger.pillstack.ui.PillStackPreferencesActivity;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.ui.PluginsActivity;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.HihigramKeywordRemindersActivity;
import org.telegram.ui.HihigramNotificationRulesActivity;
import org.telegram.ui.NotificationsCustomSettingsActivity;
import org.telegram.ui.hihigram.HihigramToolsActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import tw.nekomimi.nekogram.config.cell.AbstractConfigCell;
import tw.nekomimi.nekogram.settings.BaseNekoSettingsActivity;
import tw.nekomimi.nekogram.settings.BaseNekoXSettingsActivity;
import tw.nekomimi.nekogram.settings.GhostModeActivity;
import tw.nekomimi.nekogram.settings.HihigramAutoReadActivity;
import tw.nekomimi.nekogram.settings.HihigramLocalStarsActivity;
import tw.nekomimi.nekogram.settings.HihigramPinnedChannelsActivity;
import tw.nekomimi.nekogram.settings.HihigramSecurityActivity;
import tw.nekomimi.nekogram.settings.MainTabsCustomizeActivity;
import tw.nekomimi.nekogram.settings.NekoAboutActivity;
import tw.nekomimi.nekogram.settings.NekoAppearanceSettingsActivity;
import tw.nekomimi.nekogram.settings.NekoAyuMomentsSettingsActivity;
import tw.nekomimi.nekogram.settings.NekoAyuSpySettingsActivity;
import tw.nekomimi.nekogram.settings.NekoChatSettingsActivity;
import tw.nekomimi.nekogram.settings.NekoEmojiSettingsActivity;
import tw.nekomimi.nekogram.settings.NekoExperimentalSettingsActivity;
import tw.nekomimi.nekogram.settings.NekoGeneralSettingsActivity;
import tw.nekomimi.nekogram.settings.NekoPasscodeSettingsActivity;
import tw.nekomimi.nekogram.settings.NekoSettingsActivity;
import tw.nekomimi.nekogram.settings.NekoTranslatorSettingsActivity;
import tw.nekomimi.nekogram.settings.SidebarMenuActivity;
import tw.nekomimi.nekogram.filters.RegexFiltersSettingActivity;
import xyz.nextalone.nagram.transfer.PerformanceMonitorActivity;

public class SettingsHelper {

    public static boolean isSettingsPath(String path) {
        return "nasettings".equalsIgnoreCase(path)
                || "exterasettings".equalsIgnoreCase(path);
    }

    public static boolean isSettingsScheme(String scheme) {
        return isSettingsPath(scheme);
    }

    private static Uri normalizeDeepLink(Uri uri) {
        if (uri == null) {
            return null;
        }
        String scheme = uri.getScheme();
        boolean telegram = "tg".equalsIgnoreCase(scheme);
        boolean settings = isSettingsScheme(scheme);
        if (uri.isOpaque()) {
            if (!telegram && !settings) {
                return null;
            }
            uri = Uri.parse(scheme + "://" + uri.getEncodedSchemeSpecificPart());
        }
        ArrayList<String> segments = new ArrayList<>();
        if (settings) {
            segments.add(scheme);
        }
        // The existing tg:neko fallback uses tg://t.me/nasettings/....
        if ((telegram || settings) && !TextUtils.isEmpty(uri.getAuthority())
                && !(telegram && "t.me".equalsIgnoreCase(uri.getAuthority()))) {
            segments.add(uri.getAuthority());
        }
        segments.addAll(uri.getPathSegments());
        if (segments.isEmpty() || !isSettingsPath(segments.get(0))) {
            return null;
        }
        Uri.Builder builder = new Uri.Builder().scheme("https").authority("t.me").appendPath("nasettings");
        for (int i = 1; i < segments.size(); i++) {
            builder.appendPath(segments.get(i));
        }
        return builder.encodedQuery(uri.getEncodedQuery()).build();
    }

    public static void processDeepLink(Activity activity, Uri uri, Callback callback, Runnable unknown) {
        processDeepLink(activity, UserConfig.selectedAccount, uri, callback, unknown);
    }

    public static void processDeepLink(Activity activity, int account, Uri uri, Callback callback, Runnable unknown) {
        uri = normalizeDeepLink(uri);
        if (uri == null || account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            unknown.run();
            return;
        }
        List<String> segments = uri.getPathSegments();
        if (segments.size() > 2) {
            unknown.run();
            return;
        }
        String pluginId = uri.getQueryParameter("p");
        if (segments.size() == 1 && !TextUtils.isEmpty(pluginId)) {
            if (!PluginsController.openPluginSetting(pluginId, uri.getQueryParameter("s"), account)) {
                unknown.run();
            }
            return;
        }
        BaseFragment fragment;
        BaseNekoSettingsActivity neko_fragment = null;
        BaseNekoXSettingsActivity nekox_fragment = null;
        if (segments.size() == 1) {
            fragment = new NekoSettingsActivity();
        } else if (PasscodeHelper.getSettingsKey().equals(segments.get(1))) {
            fragment = neko_fragment = new NekoPasscodeSettingsActivity();
        } else {
            switch (segments.get(1).toLowerCase(Locale.ROOT)) {
                case "about":
                    fragment = new NekoAboutActivity();
                    break;
                case "chat":
                case "chats":
                case "c":
                    fragment = nekox_fragment = new NekoChatSettingsActivity();
                    break;
                case "appearance":
                case "a":
                    fragment = nekox_fragment = new NekoAppearanceSettingsActivity();
                    break;
                case "ayumoments":
                case "ayugrammoment":
                case "m":
                    fragment = nekox_fragment = new NekoAyuMomentsSettingsActivity();
                    break;
                case "ayuspy":
                case "spy":
                    fragment = nekox_fragment = new NekoAyuSpySettingsActivity();
                    break;
                case "extras":
                case "experimental":
                case "e":
                    fragment = nekox_fragment = new NekoExperimentalSettingsActivity();
                    break;
                case "emoji":
                    fragment = neko_fragment = new NekoEmojiSettingsActivity();
                    break;
                case "general":
                case "g":
                    fragment = nekox_fragment = new NekoGeneralSettingsActivity();
                    break;
                case "translator":
                case "translate":
                case "t":
                    fragment = nekox_fragment = new NekoTranslatorSettingsActivity();
                    break;
                case "ghostmode":
                case "ghost":
                    fragment = nekox_fragment = new GhostModeActivity();
                    break;
                case "maintabs":
                case "main_tabs":
                case "tabs":
                    fragment = nekox_fragment = new MainTabsCustomizeActivity();
                    break;
                case "sidebar":
                case "drawer":
                    fragment = neko_fragment = new SidebarMenuActivity();
                    break;
                case "pillstack":
                case "pills":
                    fragment = neko_fragment = new PillStackPreferencesActivity();
                    break;
                case "regexfilters":
                case "regex":
                    fragment = nekox_fragment = new RegexFiltersSettingActivity();
                    break;
                case "plugins":
                case "plugin":
                case "p":
                    if (!PluginsController.isPluginEngineSupported()) {
                        unknown.run();
                        return;
                    }
                    fragment = new PluginsActivity();
                    break;
                case "ai":
                    fragment = new AiPreferencesActivity();
                    break;
                case "autoread":
                case "auto-read":
                    fragment = new HihigramAutoReadActivity(account);
                    break;
                case "keywords":
                    fragment = new HihigramKeywordRemindersActivity(account);
                    break;
                case "notifications":
                case "notification-rules":
                    fragment = new HihigramNotificationRulesActivity(account);
                    break;
                case "reactions":
                    fragment = new NotificationsCustomSettingsActivity(NotificationsController.TYPE_REACTIONS_MESSAGES, new ArrayList<>(), null);
                    break;
                case "pinnedchannels":
                case "pinned-channels":
                    fragment = neko_fragment = new HihigramPinnedChannelsActivity(account);
                    break;
                case "security":
                    fragment = neko_fragment = new HihigramSecurityActivity(account);
                    break;
                case "performance":
                    fragment = new PerformanceMonitorActivity();
                    break;
                case "localstars":
                case "local-stars":
                    fragment = new HihigramLocalStarsActivity(account);
                    break;
                case "hihigram":
                case "hihigram-tools":
                case "tools":
                case "studio":
                    fragment = new HihigramToolsActivity();
                    break;
                case "declutter":
                    fragment = new org.telegram.ui.hihigram.HihigramDeclutterActivity();
                    break;
                case "menu-editor":
                case "menueditor":
                    fragment = new org.telegram.ui.hihigram.HihigramMenuEditorActivity();
                    break;
                case "link-cleaner":
                case "linkcleaner":
                    fragment = new org.telegram.ui.hihigram.HihigramLinkCleanerActivity();
                    break;
                case "ai-hub":
                case "aihub":
                    fragment = new org.telegram.ui.hihigram.HihigramAiHubActivity();
                    break;
                case "send-ux":
                case "sendux":
                    fragment = new org.telegram.ui.hihigram.HihigramSendUxActivity();
                    break;
                case "privacy-center":
                case "privacycenter":
                    fragment = new org.telegram.ui.hihigram.HihigramPrivacyCenterActivity();
                    break;
                case "message-filters":
                case "filters":
                    fragment = new org.telegram.ui.hihigram.HihigramMessageFiltersActivity();
                    break;
                case "vault":
                    fragment = new org.telegram.ui.hihigram.HihigramVaultActivity();
                    break;
                case "pinned-content":
                    fragment = new org.telegram.ui.hihigram.HihigramPinnedContentActivity();
                    break;
                case "speech":
                    fragment = new org.telegram.ui.hihigram.HihigramSpeechActivity();
                    break;
                case "admin-tools":
                    fragment = new org.telegram.ui.hihigram.HihigramAdminToolsActivity();
                    break;
                case "media-privacy":
                    fragment = new org.telegram.ui.hihigram.HihigramMediaPrivacyActivity();
                    break;
                case "wallpaper":
                    fragment = new org.telegram.ui.hihigram.HihigramWallpaperActivity();
                    break;
                case "camera2":
                case "camera_tools":
                    fragment = new org.telegram.ui.hihigram.HihigramCameraActivity();
                    break;
                case "pip":
                case "playback":
                    fragment = new org.telegram.ui.hihigram.HihigramPipPlaybackActivity();
                    break;
                case "unified-inbox":
                case "inbox":
                    fragment = new org.telegram.ui.hihigram.HihigramUnifiedInboxActivity();
                    break;
                case "peer-badges":
                case "badges":
                    fragment = new org.telegram.ui.hihigram.HihigramPeerBadgesActivity();
                    break;
                case "communities-tools":
                    fragment = new org.telegram.ui.hihigram.HihigramCommunitiesActivity();
                    break;
                case "send_logs":
                    sendLogs(activity, false);
                    return;
                default:
                    unknown.run();
                    return;
            }
        }
        // The navigation-drawer toggle moved into the sidebar manager; forward its old deep link.
        if (fragment instanceof NekoAppearanceSettingsActivity) {
            String navRow = uri.getQueryParameter("r");
            if (TextUtils.isEmpty(navRow)) {
                navRow = uri.getQueryParameter("row");
            }
            if ("navigationDrawerEnabled".equals(navRow)) {
                fragment = neko_fragment = new SidebarMenuActivity();
                nekox_fragment = null;
            }
        }
        // Older Extras links now lead to the equivalent upstream Chat control.
        String legacyRow = uri.getQueryParameter("r");
        if (TextUtils.isEmpty(legacyRow)) {
            legacyRow = uri.getQueryParameter("row");
        }
        if (fragment instanceof NekoExperimentalSettingsActivity
                && "HihigramHideReactionNotifications".equals(legacyRow)) {
            fragment = new NotificationsCustomSettingsActivity(NotificationsController.TYPE_REACTIONS_MESSAGES, new ArrayList<>(), null);
            neko_fragment = null;
            nekox_fragment = null;
            uri = uri.buildUpon().clearQuery().build();
        } else if (fragment instanceof NekoExperimentalSettingsActivity) {
            String replacement = null;
            if ("HihigramConfirmVoice".equals(legacyRow)) {
                replacement = "ConfirmAVMessage";
            } else if ("HihigramHideStickerTime".equals(legacyRow)) {
                replacement = "HideTimeForSticker";
            } else if ("HihigramDisableDoubleTapReaction".equals(legacyRow)) {
                replacement = "DoubleTapIncoming";
            }
            if (replacement != null) {
                fragment = nekox_fragment = new NekoChatSettingsActivity();
                neko_fragment = null;
                // Do not import a legacy boolean into a different control type.
                uri = uri.buildUpon().clearQuery().appendQueryParameter("r", replacement).build();
            }
        }
        // Keep shared links working after moving Hihigram tools out of Experimental.
        if (fragment instanceof NekoExperimentalSettingsActivity && legacyRow != null) {
            switch (legacyRow) {
                case "HihigramAutoRead":
                case "HihigramAutoReadRulesHeader":
                case "HihigramConfirmSend":
                case "HihigramConfirmBotCommand":
                case "HihigramHideReactionList":
                case "HihigramCollapseKeyboardAfterSend":
                case "HihigramCollapseMessageMenu":
                case "HihigramBlurMessages":
                case "HihigramBubbleBlur":
                case "HihigramMessageTransparency":
                    fragment = nekox_fragment = new NekoChatSettingsActivity();
                    break;
                case "HihigramHideProxyIcon":
                case "HihigramDisablePullDownSearch":
                case "HihigramShowOnlineBadge":
                case "ExteraForceSnow":
                case "HihigramForceLiquidGlass":
                case "HihigramBypassLiteMode":
                    fragment = nekox_fragment = new NekoAppearanceSettingsActivity();
                    break;
                case "HihigramSkipLinksWhenTranslating":
                    fragment = nekox_fragment = new NekoTranslatorSettingsActivity();
                    break;
                case "HihigramKeywordReminders":
                case "HihigramNotificationRules":
                case "HihigramDownloadSpeedHud":
                case "HihigramTransferHudOpacity":
                case "HihigramTransferHudBlur":
                case "HihigramTransferHudBorder":
                case "HihigramPerformanceMonitor":
                case "HihigramLargeFileGuard":
                case "HihigramLargeFileGuardThresholdMb":
                case "HihigramPinnedSearchChannels":
                case "HihigramSecurityCheck":
                case "HihigramScamWarning":
                    fragment = nekox_fragment = new NekoGeneralSettingsActivity();
                    break;
            }
        }
        fragment.setCurrentAccount(account);
        callback.presentFragment(fragment);
        var row = uri.getQueryParameter("r");
        if (TextUtils.isEmpty(row)) {
            row = uri.getQueryParameter("row");
        }
        var value = uri.getQueryParameter("v");
        if (TextUtils.isEmpty(value)) {
            value = uri.getQueryParameter("value");
        }
        if (!TextUtils.isEmpty(row)) {
            var rowFinal = row;
            if (neko_fragment != null) {
                BaseNekoSettingsActivity finalNeko_fragment = neko_fragment;
                AndroidUtilities.runOnUIThread(() -> finalNeko_fragment.scrollToRow(rowFinal, unknown));
            } else if (nekox_fragment != null) {
                BaseNekoXSettingsActivity finalNekoX_fragment = nekox_fragment;
                if (!TextUtils.isEmpty(value)) {
                    String finalValue = value;
                    AndroidUtilities.runOnUIThread(() -> finalNekoX_fragment.importToRow(rowFinal, finalValue, unknown));
                } else {
                    AndroidUtilities.runOnUIThread(() -> finalNekoX_fragment.scrollToRow(rowFinal, unknown));
                }
            }
        }
    }

    public interface Callback {
        void presentFragment(BaseFragment fragment);
    }

    public static ArrayList<SettingsSearchResult> onCreateSearchArray(Callback callback) {
        ArrayList<SettingsSearchResult> items = new ArrayList<>();
        String n_title = getString(R.string.NekoSettings);
        if (PluginsController.isPluginEngineSupported()) {
            items.add(new SettingsSearchResult(
                    900000,
                    getString(R.string.Plugins),
                    n_title,
                    null,
                    R.drawable.msg_plugins,
                    () -> callback.presentFragment(new PluginsActivity())
            ));
        }
        // 顶层 N 设置页：既是搜索结果分类入口，也索引其内部选项。
        BaseNekoXSettingsActivity[] pages = {
                new NekoGeneralSettingsActivity(),
                new NekoAppearanceSettingsActivity(),
                new NekoAyuMomentsSettingsActivity(),
                new NekoAyuSpySettingsActivity(),
                new NekoChatSettingsActivity(),
                new NekoExperimentalSettingsActivity(),
                new NekoTranslatorSettingsActivity(),
                // 子设置页：入口行已在父页面可搜，这里只补充索引其内部选项。
                new GhostModeActivity(),
                new MainTabsCustomizeActivity(),
                new RegexFiltersSettingActivity(),
        };
        final int topPageCount = 7;

        for (int idx = 0; idx < pages.length; idx++) {
            BaseNekoXSettingsActivity fragment = pages[idx];
            int drawable = fragment.getDrawable();
            String f_title = fragment.getTitle();
            if (idx < topPageCount && !TextUtils.isEmpty(f_title)) {
                items.add(new SettingsSearchResult(searchGuid(fragment.getClass(), "", 0), f_title, n_title, null, drawable,
                        () -> callback.presentFragment(fragment)));
            }
            for (Map.Entry<String, AbstractConfigCell> entry : fragment.getSearchRows().entrySet()) {
                String key = entry.getKey();
                Runnable open = () -> {
                    callback.presentFragment(fragment);
                    AndroidUtilities.runOnUIThread(() -> fragment.scrollToRow(key, null));
                };
                int titleIndex = 0;
                for (CharSequence title : entry.getValue().getSearchTitles()) {
                    int guid = searchGuid(fragment.getClass(), key, titleIndex++);
                    if (TextUtils.isEmpty(title) || title.toString().startsWith("LOC_ERR")) {
                        continue;
                    }
                    items.add(new SettingsSearchResult(guid, title.toString(), n_title, f_title, drawable, open));
                }
            }
        }
        items.add(new SettingsSearchResult(searchGuid(AiPreferencesActivity.class, "", 0),
                getString(R.string.AIChat), n_title, null, R.drawable.ai_chat,
                () -> callback.presentFragment(new AiPreferencesActivity())));
        items.add(new SettingsSearchResult(searchGuid(HihigramLocalStarsActivity.class, "", 0),
                getString(R.string.HihigramLocalStarsTitle), n_title, null, R.drawable.star_small_inner,
                () -> callback.presentFragment(new HihigramLocalStarsActivity(UserConfig.selectedAccount))));
        items.add(new SettingsSearchResult(searchGuid(HihigramToolsActivity.class, "", 0),
                getString(R.string.HihigramToolsTitle), n_title, null,
                R.drawable.msg_settings, () -> callback.presentFragment(new HihigramToolsActivity())));
        addSearchRow(items, callback, SidebarMenuActivity::new, SidebarMenuActivity.class,
                R.string.DrawerElements, R.string.HomeDrawer, "navigationDrawerEnabled", R.drawable.menu_newfilter);
        addSearchRow(items, callback, PillStackPreferencesActivity::new, PillStackPreferencesActivity.class,
                R.string.PillStackPills, R.string.PillStackInfiniteScrolling, "pillStackInfiniteScrolling", R.drawable.ic_ab_search);
        if (!PasscodeHelper.isSettingsHidden()) {
            items.add(new SettingsSearchResult(searchGuid(NekoPasscodeSettingsActivity.class, "", 0),
                    getString(R.string.PasscodeNeko), n_title, null, R.drawable.msg_secret,
                    () -> callback.presentFragment(new NekoPasscodeSettingsActivity())));
        }
        return items;
    }

    private static void addSearchRow(ArrayList<SettingsSearchResult> items, Callback callback,
                                     Supplier<? extends BaseNekoSettingsActivity> factory, Class<?> page,
                                     int pageTitle, int title, String key, int icon) {
        items.add(new SettingsSearchResult(searchGuid(page, key, 0), getString(title),
                getString(R.string.NekoSettings), getString(pageTitle), icon, () -> {
            BaseNekoSettingsActivity fragment = factory.get();
            callback.presentFragment(fragment);
            AndroidUtilities.runOnUIThread(() -> fragment.scrollToRow(key, null));
        }));
    }

    private static int searchGuid(Class<?> page, String key, int titleIndex) {
        // Keep search-history identities stable across row insertion, folding and locale changes.
        return 0x40000000 | ((page.getName() + ":" + key + ":" + titleIndex).hashCode() & 0x3fffffff);
    }
}
