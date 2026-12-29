package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.os.Environment;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.NotificationsService;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UnifiedPushService;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.HihigramNotificationRules;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UndoView;
import org.telegram.ui.hihigram.HihigramToolsActivity;

import java.io.File;
import java.util.Locale;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.config.CellGroup;
import tw.nekomimi.nekogram.config.cell.AbstractConfigCell;
import tw.nekomimi.nekogram.config.cell.ConfigCellCustom;
import tw.nekomimi.nekogram.config.cell.ConfigCellDivider;
import tw.nekomimi.nekogram.config.cell.ConfigCellTextDetailIcon;
import tw.nekomimi.nekogram.config.cell.ConfigCellHeader;
import tw.nekomimi.nekogram.config.cell.ConfigCellSelectBox;
import tw.nekomimi.nekogram.config.cell.ConfigCellText;
import tw.nekomimi.nekogram.config.cell.ConfigCellTextCheck;
import tw.nekomimi.nekogram.config.cell.ConfigCellTextDetail;
import tw.nekomimi.nekogram.config.cell.ConfigCellTextInput;
import tw.nekomimi.nekogram.config.cell.ConfigCellTextInput2;
import tw.nekomimi.nekogram.utils.AndroidUtil;
import xyz.nextalone.nagram.NaConfig;
import xyz.nextalone.nagram.transfer.LargeDownloadGuard;
import xyz.nextalone.nagram.transfer.PerformanceMonitorActivity;

@SuppressWarnings({"unused", "FieldCanBeLocal"})
public class NekoGeneralSettingsActivity extends BaseNekoXSettingsActivity {

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    private ListAdapter listAdapter;

    @Override
    protected RecyclerListView.SelectionAdapter getListAdapter() {
        return listAdapter;
    }

    @Override
    protected CellGroup getCellGroup() {
        return cellGroup;
    }

    @Override
    protected String getSettingsPrefix() {
        return "general";
    }

    private final CellGroup cellGroup = new CellGroup(this);

    // General
    private final AbstractConfigCell headerGeneral = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.General)));
    private final AbstractConfigCell disableNumberRoundingRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.disableNumberRounding, "4.8K -> 4777"));
    private final AbstractConfigCell preferCommonGroupsTabRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getPreferCommonGroupsTab(), getString(R.string.PreferCommonGroupsTabNotice)));
    private final AbstractConfigCell usePersianCalendarRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.usePersianCalendar, getString(R.string.UsePersianCalendarInfo)));
    private final AbstractConfigCell displayPersianCalendarByLatinRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.displayPersianCalendarByLatin));
    private final AbstractConfigCell showIdAndDcRow = cellGroup.appendCell(new ConfigCellSelectBox("ShowIdAndDc", NaConfig.INSTANCE.getIdDcType(), new String[]{
            getString(R.string.Disable),
            "Telegram API",
            "Bot API"
    }, null));
    private final AbstractConfigCell nameOrderRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NekoConfig.nameOrder, new String[]{
            getString(R.string.LastFirst),
            getString(R.string.FirstLast)
    }, null));
    private final AbstractConfigCell performanceMonitorRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("HihigramPerformanceMonitor", getString(R.string.HihigramPerformanceMonitor), getString(R.string.HihigramExtrasPerformanceAbout), 0, true, () -> {
        PerformanceMonitorActivity monitor = new PerformanceMonitorActivity();
        monitor.setCurrentAccount(currentAccount);
        presentFragment(monitor);
    }));
    private final AbstractConfigCell dividerGeneral = cellGroup.appendCell(new ConfigCellDivider());

    // Storage
    private final AbstractConfigCell headerStorage = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.StorageSettings)));
    private final AbstractConfigCell saveToChatSubfolderRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getSaveToChatSubfolder()));
    private final AbstractConfigCell customSavePathRow = cellGroup.appendCell(new ConfigCellTextDetail(
            NekoConfig.customSavePath,
            getString(R.string.customSavePath),
            getString(R.string.customSavePathHint),
            this::sanitizeCustomSavePath,
            this::shouldShowCustomSavePathInputError,
            this::formatCustomSavePathDetail));

    private final AbstractConfigCell dividerStorage = cellGroup.appendCell(new ConfigCellDivider());

    // Connections
    private final AbstractConfigCell headerConnection = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.Connection)));
    private final AbstractConfigCell useIPv6Row = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.useIPv6));
    private final AbstractConfigCell disableProxyWhenVpnEnabledRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDisableProxyWhenVpnEnabled()));
    private final AbstractConfigCell defaultHlsVideoQualityRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getDefaultHlsVideoQuality(), new String[]{
            getString(R.string.QualityAuto),
            getString(R.string.QualityOriginal),
            getString(R.string.Quality1440),
            getString(R.string.Quality1080),
            getString(R.string.Quality720),
            getString(R.string.Quality144),
    }, null));
    private final AbstractConfigCell dnsTypeRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NekoConfig.dnsType, new String[]{
            getString(R.string.MapPreviewProviderTelegram),
            getString(R.string.NagramX),
            getString(R.string.DnsTypeSystem),
            getString(R.string.CustomDoH),
    }, null));
    private final AbstractConfigCell customDoHRow = cellGroup.appendCell(new ConfigCellTextInput2(null, NekoConfig.customDoH, "https://1.0.0.1/dns-query, https://...", null));
    private final AbstractConfigCell dividerConnection = cellGroup.appendCell(new ConfigCellDivider());

    // Map
    private final AbstractConfigCell headerMap = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.Map)));
    private final AbstractConfigCell mapProviderRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.useOpenFreeMap, null, getString(R.string.MapProviderOpenFreeMap)));
    private final AbstractConfigCell mapPreviewRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NekoConfig.mapPreviewProvider, new String[]{
            getString(R.string.MapPreviewProviderTelegram),
            getString(R.string.MapPreviewProviderYandexNax),
            getString(R.string.MapPreviewProviderGoogle),
            getString(R.string.MapPreviewProviderNobody)
    }, null));
    private final AbstractConfigCell dividerMap = cellGroup.appendCell(new ConfigCellDivider());

    // Privacy
    private final AbstractConfigCell headerPrivacy = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.PrivacyTitle)));
    private final AbstractConfigCell hidePhoneRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.hidePhone));
    private final AbstractConfigCell replaceBlockedMyInfoRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getReplaceBlockedMyInfo(), getString(R.string.ReplaceBlockedMyInfoDescription)));
    private final AbstractConfigCell disableSystemAccountRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.disableSystemAccount));
    private final AbstractConfigCell disableCrashlyticsCollectionRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDisableCrashlyticsCollection()));
    private final AbstractConfigCell hihigramToolsRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("HihigramTools", getString(R.string.HihigramToolsTitle), getString(R.string.HihigramToolsInfo), R.drawable.msg_settings, true, () -> presentFragment(new HihigramToolsActivity())));
    private final AbstractConfigCell securityCheckRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("HihigramSecurityCheck", getString(R.string.HihigramSecurityCheck), getString(R.string.HihigramExtrasSecurityAbout), 0, true, () -> presentFragment(new HihigramSecurityActivity(currentAccount))));
    private final AbstractConfigCell hihigramPrivacyRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("HihigramPrivacyCenter", getString(R.string.HihigramGroupPrivacyTitle), getString(R.string.HihigramGroupPrivacyAbout), 0, true, () -> presentFragment(new org.telegram.ui.hihigram.HihigramPrivacyCenterActivity())));
    private final AbstractConfigCell hihigramVaultRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("HihigramVault", getString(R.string.HihigramGroupVaultTitle), getString(R.string.HihigramGroupVaultAbout), 0, true, () -> presentFragment(new org.telegram.ui.hihigram.HihigramVaultActivity())));
    private final AbstractConfigCell botPrivacyRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("BotPrivacy", getString(R.string.OEBotPrivacyAccount), getString(R.string.OEBotPrivacyInfo), 0, true, this::showBotPrivacyDialog));
    private final AbstractConfigCell scamWarningRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getScamWarning()));
    private final AbstractConfigCell dividerPrivacy = cellGroup.appendCell(new ConfigCellDivider());

    // Notifications
    private final AbstractConfigCell headerNotifications = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.Notifications)));
    private final AbstractConfigCell pushServiceTypeRow = cellGroup.appendCell(new ConfigCellSelectBox(null, NaConfig.INSTANCE.getPushServiceType(), new String[]{
            getString(R.string.PushServiceTypeInApp),
            getString(R.string.PushServiceTypeFCM),
            getString(R.string.PushServiceTypeUnified),
            getString(R.string.PushServiceTypeMicroG),
            getString(R.string.PushServiceTypeUnifiedFcm),
    }, null));
    private final AbstractConfigCell pushServiceTypeUnifiedGatewayRow = cellGroup.appendCell(new ConfigCellTextInput(null, NaConfig.INSTANCE.getPushServiceTypeUnifiedGateway(), UnifiedPushService.UP_GATEWAY_DEFAULT, null, (input) -> input.isEmpty() ? (String) NaConfig.INSTANCE.getPushServiceTypeUnifiedGateway().defaultValue : input));
    private final AbstractConfigCell pushServiceTypeUnifiedFcmVapidKeyRow = cellGroup.appendCell(new ConfigCellTextInput(null, NaConfig.INSTANCE.getPushServiceTypeUnifiedFcmVapidKey(), UnifiedPushService.UP_FCM_VAPID_DEFAULT, null, (input) -> input.isEmpty() ? (String) NaConfig.INSTANCE.getPushServiceTypeUnifiedFcmVapidKey().defaultValue : input));
    private final AbstractConfigCell pushServiceTypeInAppDialogRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getPushServiceTypeInAppDialog()));
    private final AbstractConfigCell disableNotificationBubblesRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.disableNotificationBubbles));
    private final AbstractConfigCell keywordRemindersRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("HihigramKeywordReminders", getString(R.string.HihigramKeywordReminders), null, 0, true, () -> presentFragment(new org.telegram.ui.HihigramKeywordRemindersActivity(currentAccount))));
    private final AbstractConfigCell notificationRulesRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("HihigramNotificationRules", getString(R.string.HihigramNotificationRules), null, 0, true, () -> presentFragment(new org.telegram.ui.HihigramNotificationRulesActivity(currentAccount))));
    private final AbstractConfigCell dividerNotifications = cellGroup.appendCell(new ConfigCellDivider());

    private final AbstractConfigCell headerSearch = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.Search)));
    private final AbstractConfigCell pinnedSearchChannelsRow = cellGroup.appendCell(new ConfigCellTextDetailIcon("HihigramPinnedSearchChannels", getString(R.string.HihigramPinnedSearchChannels), getString(R.string.HihigramExtrasPinnedAbout), 0, true, () -> presentFragment(new HihigramPinnedChannelsActivity(currentAccount))));
    private final AbstractConfigCell dividerSearch = cellGroup.appendCell(new ConfigCellDivider());

    // AutoDownload
    private final AbstractConfigCell headerAutoDownload = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.AutoDownload)));
    private final AbstractConfigCell win32Row = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.disableAutoDownloadingWin32Executable));
    private final AbstractConfigCell archiveRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.disableAutoDownloadingArchive));
    private final AbstractConfigCell noPreloadTrackIfRepeatOneRow = cellGroup.appendCell(new ConfigCellTextCheck(NekoConfig.noPreloadTrackIfRepeatOne));
    private final AbstractConfigCell largeFileGuardRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getLargeFileGuard(), getString(R.string.HihigramTransferThresholdInfo)));
    private final AbstractConfigCell largeFileGuardThresholdRow = cellGroup.appendCell(new ConfigCellCustom("HihigramLargeFileGuardThresholdMb", CellGroup.ITEM_TYPE_TEXT_SETTINGS_CELL, true));
    private final AbstractConfigCell dividerAutoDownload = cellGroup.appendCell(new ConfigCellDivider());

    private final AbstractConfigCell headerTransferHud = cellGroup.appendCell(new ConfigCellHeader(getString(R.string.HihigramDownloadSpeedHud)));
    private final AbstractConfigCell downloadSpeedHudRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getDownloadSpeedHud()));
    private final AbstractConfigCell etaRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getEta(), getString(R.string.HihigramEtaAbout)));
    private final AbstractConfigCell transferHudOpacityRow = cellGroup.appendCell(new ConfigCellCustom("HihigramTransferHudOpacity", CellGroup.ITEM_TYPE_TEXT_SETTINGS_CELL, true));
    private final AbstractConfigCell transferHudBlurRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getTransferHudBlur(), getString(R.string.HihigramTransferHudBlurAbout)));
    private final AbstractConfigCell transferHudBorderRow = cellGroup.appendCell(new ConfigCellTextCheck(NaConfig.INSTANCE.getTransferHudBorder(), getString(R.string.HihigramTransferHudBorderAbout)));
    private final AbstractConfigCell dividerTransferHud = cellGroup.appendCell(new ConfigCellDivider());

    public NekoGeneralSettingsActivity() {
        if (!shouldShowPersian()) {
            cellGroup.rows.remove(usePersianCalendarRow);
            cellGroup.rows.remove(displayPersianCalendarByLatinRow);
        }

        checkCustomDoHRows();
        checkPushServiceTypeRows();
        addRowsToMap(cellGroup);
    }

    @SuppressLint({"NewApi", "NotifyDataSetChanged", "UseCompatLoadingForDrawables"})
    @Override
    public View createView(Context context) {
        View superView = super.createView(context);

        listAdapter = new ListAdapter(context);

        listView.setAdapter(listAdapter);

        setupDefaultListeners();

        // Cells: Set OnSettingChanged Callbacks
        cellGroup.callBackSettingsChanged = (key, newValue) -> {
            if (key.equals(NekoConfig.disableSystemAccount.getKey())) {
                if ((boolean) newValue) {
                    getContactsController().deleteUnknownAppAccounts();
                } else {
                    for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                        ContactsController.getInstance(a).checkAppAccount();
                    }
                }
            } else if (key.equals(NekoConfig.useOpenFreeMap.getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESTART, null, null);
            } else if (key.equals(NekoConfig.mapPreviewProvider.getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESTART, null, null);
            } else if (key.equals(NaConfig.INSTANCE.getPushServiceType().getKey())) {
                if ((int) newValue == 0) {
                    AndroidUtil.setPushService(false);
                    ApplicationLoader.startPushService();
                } else {
                    NaConfig.INSTANCE.getPushServiceTypeInAppDialog().setConfigBool(false);
                    AndroidUtilities.runOnUIThread(() -> context.stopService(new Intent(context, NotificationsService.class)));
                }
                checkPushServiceTypeRows();
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESTART, null, null);
            } else if (key.equals(NaConfig.INSTANCE.getPushServiceTypeInAppDialog().getKey())) {
                ApplicationLoader.applicationContext.stopService(new Intent(ApplicationLoader.applicationContext, NotificationsService.class));
                ApplicationLoader.startPushService();
            } else if (key.equals(NaConfig.INSTANCE.getPushServiceTypeUnifiedGateway().getKey()) || key.equals(NaConfig.INSTANCE.getPushServiceTypeUnifiedFcmVapidKey().getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESTART, null, null);
            } else if (key.equals(NaConfig.INSTANCE.getDisableCrashlyticsCollection().getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESTART, null, null);
            } else if (key.equals(NekoConfig.usePersianCalendar.getKey())) {
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESTART, null, null);
            } else if (key.equals(NekoConfig.dnsType.getKey())) {
                checkCustomDoHRows();
                tooltip.showWithAction(0, UndoView.ACTION_NEED_RESTART, null, null);
            } else if (key.equals(NaConfig.INSTANCE.getSaveToChatSubfolder().getKey())) {
                listAdapter.notifyItemChanged(cellGroup.rows.indexOf(customSavePathRow));
            }
        };

        return superView;
    }

    @Override
    protected void onCustomCellClick(View view, int position, float x, float y) {
        if (cellGroup.rows.get(position) == largeFileGuardThresholdRow) {
            LargeDownloadGuard.showThresholdPicker(this, () -> listAdapter.notifyItemChanged(position));
        } else if (cellGroup.rows.get(position) == transferHudOpacityRow) {
            String[] values = {"0%", "25%", "50%", "75%", "85%", "100%"};
            int[] opacity = {0, 25, 50, 75, 85, 100};
            int selected = -1;
            for (int i = 0; i < opacity.length; i++) {
                if (opacity[i] == NaConfig.INSTANCE.getTransferHudOpacity().Int()) {
                    selected = i;
                    break;
                }
            }
            showSingleChoiceDialog(getParentActivity(), R.string.HihigramTransferHudOpacity, values, selected, getResourceProvider(), i -> {
                NaConfig.INSTANCE.getTransferHudOpacity().setConfigInt(opacity[i]);
                listAdapter.notifyItemChanged(position);
            });
        }
    }

    private void showUnifiedPushStatistics() {
        if (getParentActivity() == null) {
            return;
        }

        String txt;
        long num = UnifiedPushService.getNumOfReceivedNotifications();
        if (num == 0) {
            txt = getString(R.string.UnifiedPushNeverReceivedNotifications);
        } else {
            txt = LocaleController.formatString(
                    R.string.UnifiedPushLastReceivedNotification,
                    (SystemClock.elapsedRealtime() - UnifiedPushService.getLastReceivedNotification()) / 1000,
                    num
            );
        }
        // The Web Push token also carries its auth secret
        String endpoint = SharedConfig.pushString;
        try {
            endpoint = new JSONObject(endpoint).optString("endpoint", endpoint);
        } catch (JSONException ignored) {
        }
        txt += "\n\n" + LocaleController.formatString(R.string.UnifiedPushCurrentEndpoint, endpoint);

        showDialog(new AlertDialog.Builder(getParentActivity())
                .setTitle(getString(R.string.PushServiceTypeUnified))
                .setMessage(txt)
                .setPositiveButton(getString(R.string.OK), null)
                .create());
    }

    @Override
    protected boolean onItemLongClick(View view, int position, float x, float y) {
        AbstractConfigCell a = cellGroup.rows.get(position);
        if (a == pushServiceTypeUnifiedGatewayRow || a == pushServiceTypeUnifiedFcmVapidKeyRow) {
            ItemOptions options = makeLongClickOptions(view);
            options.add(R.drawable.msg_stats, getString(R.string.Statistics), this::showUnifiedPushStatistics);
            addDefaultLongClickOptions(options, "general", position);
            showLongClickOptions(view, options);
            return true;
        }
        return false;
    }

    @Override
    public int getBaseGuid() {
        return 12000;
    }

    @Override
    public int getDrawable() {
        return R.drawable.msg_media;
    }

    @Override
    public String getTitle() {
        return getString(R.string.General);
    }

    // impl ListAdapter
    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        protected void onBindDefaultViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            AbstractConfigCell row = cellGroup.rows.get(position);
            if (holder.itemView instanceof TextDetailSettingsCell detailCell
                    && (row == keywordRemindersRow || row == notificationRulesRow)) {
                HihigramNotificationRules rules = HihigramNotificationRules.forAccount(currentAccount);
                boolean enabled = row == keywordRemindersRow ? rules.keywords().isEnabled() : rules.isEnabled();
                detailCell.setMultilineDetail(true);
                detailCell.setTextAndValue(
                        getString(row == keywordRemindersRow ? R.string.HihigramKeywordReminders : R.string.HihigramNotificationRules),
                        getString(enabled ? R.string.HihigramExtrasEnabledEdit : R.string.HihigramExtrasDisabledEdit),
                        cellGroup.needSetDivider(row));
            }
        }

        @Override
        protected void onBindCustomViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder.itemView instanceof TextSettingsCell textCell) {
                if (cellGroup.rows.get(position) == largeFileGuardThresholdRow) {
                    textCell.setTextAndValue(getString(R.string.HihigramLargeFileGuardThresholdMb), LargeDownloadGuard.getThresholdLabel(), cellGroup.needSetDivider(largeFileGuardThresholdRow));
                } else if (cellGroup.rows.get(position) == transferHudOpacityRow) {
                    textCell.setTextAndValue(getString(R.string.HihigramTransferHudOpacity), Math.max(0, Math.min(100, NaConfig.INSTANCE.getTransferHudOpacity().Int())) + "%", cellGroup.needSetDivider(transferHudOpacityRow));
                }
            }
        }
    }

    private void checkCustomDoHRows() {
        boolean useDoH = NekoConfig.dnsType.Int() == NekoConfig.DNS_TYPE_CUSTOM_DOH;
        if (listAdapter == null) {
            if (!useDoH) {
                cellGroup.rows.remove(customDoHRow);
            }
            return;
        }
        if (useDoH) {
            final int index = cellGroup.rows.indexOf(dnsTypeRow);
            if (!cellGroup.rows.contains(customDoHRow)) {
                cellGroup.rows.add(index + 1, customDoHRow);
                listAdapter.notifyItemInserted(index + 1);
            }
        } else {
            int customDoHRowIndex = cellGroup.rows.indexOf(customDoHRow);
            if (customDoHRowIndex != -1) {
                cellGroup.rows.remove(customDoHRow);
                listAdapter.notifyItemRemoved(customDoHRowIndex);
            }
        }
    }

    private void checkPushServiceTypeRows() {
        boolean useInApp = NaConfig.INSTANCE.getPushServiceType().Int() == 0;
        boolean useUnifiedFcm = NaConfig.INSTANCE.getPushServiceType().Int() == 4;
        boolean useUnified = NaConfig.INSTANCE.getPushServiceType().Int() == 2 || useUnifiedFcm;
        if (listAdapter == null) {
            if (!useInApp) {
                cellGroup.rows.remove(pushServiceTypeInAppDialogRow);
            }
            if (!useUnified) {
                cellGroup.rows.remove(pushServiceTypeUnifiedGatewayRow);
            }
            if (!useUnifiedFcm) {
                cellGroup.rows.remove(pushServiceTypeUnifiedFcmVapidKeyRow);
            }
            return;
        }
        if (useInApp) {
            final int index = cellGroup.rows.indexOf(pushServiceTypeRow);
            if (!cellGroup.rows.contains(pushServiceTypeInAppDialogRow)) {
                cellGroup.rows.add(index + 1, pushServiceTypeInAppDialogRow);
                listAdapter.notifyItemInserted(index + 1);
            }
        } else {
            int rowIndex = cellGroup.rows.indexOf(pushServiceTypeInAppDialogRow);
            if (rowIndex != -1) {
                cellGroup.rows.remove(pushServiceTypeInAppDialogRow);
                listAdapter.notifyItemRemoved(rowIndex);
            }
        }
        if (useUnified) {
            final int index = cellGroup.rows.indexOf(pushServiceTypeRow);
            if (!cellGroup.rows.contains(pushServiceTypeUnifiedGatewayRow)) {
                cellGroup.rows.add(index + 1, pushServiceTypeUnifiedGatewayRow);
                listAdapter.notifyItemInserted(index + 1);
            }
        } else {
            int rowIndex = cellGroup.rows.indexOf(pushServiceTypeUnifiedGatewayRow);
            if (rowIndex != -1) {
                cellGroup.rows.remove(pushServiceTypeUnifiedGatewayRow);
                listAdapter.notifyItemRemoved(rowIndex);
            }
        }
        if (useUnifiedFcm) {
            final int index = cellGroup.rows.indexOf(pushServiceTypeUnifiedGatewayRow);
            if (!cellGroup.rows.contains(pushServiceTypeUnifiedFcmVapidKeyRow)) {
                cellGroup.rows.add(index + 1, pushServiceTypeUnifiedFcmVapidKeyRow);
                listAdapter.notifyItemInserted(index + 1);
            }
        } else {
            int rowIndex = cellGroup.rows.indexOf(pushServiceTypeUnifiedFcmVapidKeyRow);
            if (rowIndex != -1) {
                cellGroup.rows.remove(pushServiceTypeUnifiedFcmVapidKeyRow);
                listAdapter.notifyItemRemoved(rowIndex);
            }
        }
        addRowsToMap(cellGroup);
    }

    private boolean shouldShowPersian() {
        Locale locale = LocaleController.getInstance().getCurrentLocale();
        return locale != null && locale.getLanguage().equals("fa");
    }

    private String formatCustomSavePathDetail(String rawValue) {
        String folderName = rawValue == null ? "" : rawValue.trim();
        if (NaConfig.INSTANCE.getSaveToChatSubfolder().Bool()) {
            folderName = TextUtils.isEmpty(folderName) ? "<chat_name>" : folderName + File.separator + "<chat_name>";
        }
        return buildCustomSaveAbsolutePath(Environment.DIRECTORY_DOWNLOADS, folderName);
    }

    private String buildCustomSaveAbsolutePath(String directory, String folderName) {
        File root = Environment.getExternalStoragePublicDirectory(directory);
        if (TextUtils.isEmpty(folderName)) {
            return root.getAbsolutePath();
        }
        return new File(root, folderName).getAbsolutePath();
    }

    private boolean shouldShowCustomSavePathInputError(String input, String output) {
        if (TextUtils.isEmpty(input)) {
            return false;
        }
        String normalized = input.trim();
        if (normalized.isEmpty()) {
            return false;
        }
        return !normalized.equals(output);
    }

    private String sanitizeCustomSavePath(String input) {
        if (TextUtils.isEmpty(input)) {
            return "";
        }
        String normalized = input.trim();
        if (normalized.isEmpty()) {
            return "";
        }
        if (normalized.matches("^(?!\\.{1,2}$)[A-Za-z0-9._ -]{1,255}$")) {
            return normalized;
        }
        return (String) NekoConfig.customSavePath.defaultValue;
    }

    private void showBotPrivacyDialog() {
        if (getParentActivity() == null) return;
        app.exteraless.privacy.BotPrivacyConfig.init();
        java.util.ArrayList<String> labels = new java.util.ArrayList<>();
        java.util.ArrayList<Long> userIds = new java.util.ArrayList<>();
        labels.add(getString(R.string.OEBotPrivacyOff));
        userIds.add(0L);
        labels.add(getString(R.string.OEBotPrivacyAlwaysAsk));
        userIds.add(-1L);

        int checked = 0;
        if (app.exteraless.privacy.BotPrivacyConfig.botPrivacyAlwaysAsk.Bool()) {
            checked = 1;
        }
        long configuredId = app.exteraless.privacy.BotPrivacyConfig.botPrivacyUserId.Long();
        boolean enabled = app.exteraless.privacy.BotPrivacyConfig.botPrivacyEnabled.Bool();
        for (int acc : app.exteraless.privacy.BotAccountRouter.accounts()) {
            if (tw.nekomimi.nekogram.helpers.PasscodeHelper.isAccountHidden(acc)) continue;
            long uid = org.telegram.messenger.UserConfig.getInstance(acc).getClientUserId();
            labels.add(app.exteraless.privacy.BotAccountRouter.accountName(acc));
            userIds.add(uid);
            if (enabled && !app.exteraless.privacy.BotPrivacyConfig.botPrivacyAlwaysAsk.Bool() && uid == configuredId) {
                checked = labels.size() - 1;
            }
        }
        CharSequence[] items = labels.toArray(new CharSequence[0]);
        if (checked >= 0 && checked < items.length) {
            items[checked] = "✓ " + items[checked];
        }
        new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(getString(R.string.OEBotPrivacyAccount))
                .setItems(items, (dialog, which) -> {
                    long chosen = userIds.get(which);
                    if (chosen == 0L) {
                        app.exteraless.privacy.BotPrivacyConfig.botPrivacyEnabled.setConfigBool(false);
                        app.exteraless.privacy.BotPrivacyConfig.botPrivacyAlwaysAsk.setConfigBool(false);
                    } else if (chosen == -1L) {
                        app.exteraless.privacy.BotPrivacyConfig.botPrivacyEnabled.setConfigBool(true);
                        app.exteraless.privacy.BotPrivacyConfig.botPrivacyAlwaysAsk.setConfigBool(true);
                    } else {
                        app.exteraless.privacy.BotPrivacyConfig.botPrivacyEnabled.setConfigBool(true);
                        app.exteraless.privacy.BotPrivacyConfig.botPrivacyAlwaysAsk.setConfigBool(false);
                        app.exteraless.privacy.BotPrivacyConfig.botPrivacyUserId.setConfigLong(chosen);
                    }
                    dialog.dismiss();
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .show();
    }
}
