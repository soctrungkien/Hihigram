package com.exteragram.messenger.plugins.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.exteragram.messenger.ExteraConfig;
import com.exteragram.messenger.plugins.Plugin;
import com.exteragram.messenger.plugins.PluginsConstants;
import com.exteragram.messenger.plugins.PluginsController;
import com.exteragram.messenger.plugins.PythonPluginsEngine;
import com.exteragram.messenger.plugins.catalog.PluginCatalogController;
import com.exteragram.messenger.plugins.catalog.ui.PluginCatalogActivity;
import com.exteragram.messenger.preferences.BasePreferencesActivity;
import com.exteragram.messenger.plugins.ui.components.EmptyPluginsView;
import com.exteragram.messenger.plugins.ui.components.PluginCell;
import com.exteragram.messenger.plugins.ui.components.PluginCellDelegate;
import com.exteragram.messenger.plugins.ui.components.PluginTranslateButton;
import com.exteragram.messenger.plugins.utils.PluginsWatchdog;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.SimpleActionBarMenu;
import org.telegram.ui.ActionBar.SimpleActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import xyz.nextalone.nagram.NaConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PluginsActivity extends BasePreferencesActivity implements NotificationCenter.NotificationCenterDelegate {
    private static final int REQUEST_PICK_PLUGIN = 9001;
    private static final int REQUEST_PICK_BACKUP = 9002;
    private static final int REQUEST_SHARE_BACKUP = 9003;
    private static final int MENU_EXPORT_PLUGINS = 10;
    private static final int MENU_IMPORT_PLUGINS = 11;
    private static final int BUTTON_TOGGLE_ENGINE = 1;
    private static final int BUTTON_SAFE_MODE = 2;

    private ActionBarMenuItem searchItem;
    private ActionBarMenuItem installItem;
    private ActionBarMenuItem infoItem;
    private ActionBarMenuItem translateItem;
    private PluginTranslateButton translateButton;
    private boolean translateRebindPending;
    private ViewTreeObserver.OnPreDrawListener translateRebindListener;
    private final Set<PluginSettingsTranslation> translateSessions = new HashSet<>();
    private final PluginSettingsTranslation.Listener translateSessionListener = failed -> updateTranslateButton();
    private boolean searching;
    private String query;
    private boolean isSwitchingEngineState;
    private final Set<String> togglingPlugins = new HashSet<>();

    @Override
    protected CharSequence getTitle() {
        return LocaleController.getString(R.string.Plugins);
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(android.content.Context context) {
        View view = super.createView(context);
        listView.setPadding(0, 0, 0, AndroidUtilities.navigationBarHeight + AndroidUtilities.dp(12));
        listView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING && getParentActivity() != null) {
                    AndroidUtilities.hideKeyboard(getParentActivity().getCurrentFocus());
                }
            }
        });

        SimpleActionBarMenu menu = simpleActionBar.createMenu();
        searchItem = menu.addItem(0, R.drawable.ic_ab_search)
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchExpand() {
                        searching = true;
                        listView.adapter.update(true);
                        listView.scrollToPosition(0);
                        if (infoItem != null) {
                            infoItem.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onSearchCollapse() {
                        searching = false;
                        query = null;
                        listView.adapter.update(true);
                        listView.scrollToPosition(0);
                        if (infoItem != null) {
                            infoItem.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        query = editText.getText().toString();
                        listView.adapter.update(true);
                        listView.scrollToPosition(0);
                    }
                });
        searchItem.setSearchFieldHint(LocaleController.getString(R.string.Search));
        updateSearchVisibility(false);

        installItem = menu.addItem(2, R.drawable.msg_add);
        installItem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openPluginPicker();
            }
        });

        infoItem = menu.addItem(1, R.drawable.msg_info);
        infoItem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                presentFragment(new PluginsInfoActivity());
            }
        });

        ActionBarMenuItem catalogItem = menu.addItem(3, R.drawable.settings_business);
        catalogItem.setContentDescription(com.exteragram.messenger.plugins.PluginStrings.get(R.string.HihigramPluginCatalog));
        catalogItem.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                presentFragment(new PluginCatalogActivity(PluginCatalogController.DEFAULT_REPOSITORY_ID));
            }
        });
        translateItem = menu.addItem(5, 0);
        translateItem.setContentDescription(LocaleController.getString(R.string.HihigramPluginListTranslation));
        // the item only hosts the button: its own icon view would duplicate the drawing
        translateItem.getIconView().setVisibility(View.GONE);
        translateButton = new PluginTranslateButton(context, getResourceProvider());
        translateItem.addView(translateButton, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        translateItem.setOnClickListener(v -> togglePluginListTranslation());
        updateTranslateButton();

        ActionBarMenuItem otherItem = menu.addItem(4, R.drawable.ic_ab_other);
        otherItem.addSubItem(MENU_EXPORT_PLUGINS, R.drawable.msg_shareout, LocaleController.getString(R.string.HihigramPluginsExportAll));
        otherItem.addSubItem(MENU_IMPORT_PLUGINS, R.drawable.msg_download, LocaleController.getString(R.string.HihigramPluginsImportAll));
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == MENU_EXPORT_PLUGINS) {
                    exportPlugins();
                } else if (id == MENU_IMPORT_PLUGINS) {
                    importPlugins();
                } else if (id == -1) {
                    finishFragment();
                }
            }
        });
        return view;
    }

    private void exportPlugins() {
        PluginsController.runOnPluginsQueue(() -> {
            final File archive = app.exteraless.plugins.PluginsBackup.export();
            AndroidUtilities.runOnUIThread(() -> {
                if (archive == null) {
                    BulletinFactory.of(this)
                            .createSimpleBulletin(R.raw.info, LocaleController.getString(R.string.PluginsNotFound))
                            .show();
                    return;
                }
                try {
                    Uri uri = androidx.core.content.FileProvider.getUriForFile(getParentActivity(),
                            ApplicationLoader.getApplicationId() + ".provider", archive);
                    Intent intent = new Intent(Intent.ACTION_SEND);
                    intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    intent.putExtra(Intent.EXTRA_STREAM, uri);
                    intent.setType("application/zip");
                    startActivityForResult(Intent.createChooser(intent,
                            LocaleController.getString(R.string.HihigramPluginsExportAll)), REQUEST_SHARE_BACKUP);
                } catch (Throwable t) {
                    FileLog.e("Failed to share plugin backup", t);
                }
            });
        });
    }

    private void importPlugins() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(intent, REQUEST_PICK_BACKUP);
        } catch (Exception e) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.ErrorOccurred)).show();
        }
    }

    private void openPluginPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(intent, REQUEST_PICK_PLUGIN);
        } catch (Exception e) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.ErrorOccurred)).show();
        }
    }

    private String resolveDisplayName(Uri uri) {
        if (uri == null || getParentActivity() == null) {
            return null;
        }
        Cursor cursor = null;
        try {
            cursor = getParentActivity().getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    return cursor.getString(index);
                }
            }
        } catch (Exception ignore) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return null;
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_PICK_BACKUP && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            Activity activity = getParentActivity();
            if (activity != null) {
                PluginsController.runOnPluginsQueue(() -> {
                    File file = null;
                    try {
                        File cacheDir = new File(activity.getCacheDir(), "plugin_imports");
                        if (!cacheDir.exists() && !cacheDir.mkdirs()) {
                            throw new IllegalStateException("Failed to create plugin import cache dir");
                        }
                        file = File.createTempFile("plugins_backup_", ".zip", cacheDir);
                        try (InputStream inputStream = activity.getContentResolver().openInputStream(uri);
                             OutputStream outputStream = new FileOutputStream(file)) {
                            if (inputStream == null) {
                                throw new IllegalStateException("inputStream == null");
                            }
                            byte[] buffer = new byte[8192];
                            int read;
                            while ((read = inputStream.read(buffer)) != -1) {
                                outputStream.write(buffer, 0, read);
                            }
                            outputStream.flush();
                        }
                        final File archive = file;
                        app.exteraless.plugins.PluginsBackup.importAll(archive, (imported, total) -> {
                            archive.delete();
                            AndroidUtilities.runOnUIThread(() -> {
                                if (fragmentView == null) {
                                    return;
                                }
                                BulletinFactory.of(PluginsActivity.this)
                                        .createSimpleBulletin(R.raw.contact_check,
                                                LocaleController.formatString(R.string.HihigramPluginsImportResult, imported, total))
                                        .show();
                                listView.adapter.update(true);
                            });
                        });
                    } catch (Throwable e) {
                        FileLog.e("Failed to import plugin backup", e);
                        if (file != null) {
                            file.delete();
                        }
                        AndroidUtilities.runOnUIThread(() -> {
                            if (fragmentView != null) {
                                BulletinFactory.of(PluginsActivity.this)
                                        .createSimpleBulletin(R.raw.error, LocaleController.getString(R.string.ErrorOccurred))
                                        .show();
                            }
                        });
                    }
                });
            }
        }
        if (requestCode == REQUEST_PICK_PLUGIN && resultCode == Activity.RESULT_OK && data != null) {
            Uri uri = data.getData();
            Activity activity = getParentActivity();
            if (uri != null && activity != null) {
                // Copying and unpacking can touch hundreds of files: keep the UI thread free.
                PluginsController.runOnPluginsQueue(() -> {
                    try {
                        File cacheDir = new File(activity.getCacheDir(), "plugin_imports");
                        if (!cacheDir.exists() && !cacheDir.mkdirs()) {
                            throw new IllegalStateException("Failed to create plugin import cache dir");
                        }
                        File file = File.createTempFile("plugin_import_", PluginsConstants.PLUGINS_EXT, cacheDir);
                        try (InputStream inputStream = activity.getContentResolver().openInputStream(uri);
                             OutputStream outputStream = new FileOutputStream(file)) {
                            if (inputStream == null) {
                                throw new IllegalStateException("inputStream == null");
                            }
                            byte[] buffer = new byte[4 * 1024];
                            int read;
                            while ((read = inputStream.read(buffer)) != -1) {
                                outputStream.write(buffer, 0, read);
                            }
                            outputStream.flush();
                        }
                        String archiveDir = null;
                        String archiveSha256 = null;
                        if (com.exteragram.messenger.plugins.utils.PluginArchiveHelper.isZip(file)) {
                            File unpackDir = new File(cacheDir, "unpacked_" + System.currentTimeMillis());
                            com.exteragram.messenger.plugins.utils.PluginArchiveHelper.Unpacked unpacked =
                                    com.exteragram.messenger.plugins.utils.PluginArchiveHelper.unpackArchive(file, unpackDir);
                            if (unpacked == null || !unpacked.isValid()) {
                                com.exteragram.messenger.plugins.utils.PluginArchiveHelper.deleteRecursive(unpackDir);
                                throw new IllegalStateException("Cannot unpack plugin archive");
                            }
                            file = unpacked.mainFile;
                            archiveDir = unpacked.dir.getAbsolutePath();
                            archiveSha256 = unpacked.sha256;
                            if (file == null) {
                                file = com.exteragram.messenger.plugins.dex.DexPluginsEngine.resolveDexFile(unpacked.dir);
                                if (file == null) {
                                    throw new IllegalStateException("Plugin archive has no Python module or DEX payload");
                                }
                            }
                        }
                        final File mainFile = file;
                        final String finalArchiveDir = archiveDir;
                        final String finalArchiveSha256 = archiveSha256;
                        AndroidUtilities.runOnUIThread(() -> {
                            if (fragmentView == null) {
                                return;
                            }
                            PluginsController.getInstance().showInstallDialog(PluginsActivity.this,
                                    new com.exteragram.messenger.plugins.ui.components.InstallPluginBottomSheet.PluginInstallParams(
                                            mainFile.getAbsolutePath(), false, finalArchiveDir, finalArchiveSha256));
                        });
                    } catch (Throwable e) {
                        FileLog.e("Failed to import plugin from uri " + uri, e);
                        AndroidUtilities.runOnUIThread(() -> {
                            if (fragmentView == null) {
                                return;
                            }
                            BulletinFactory.of(PluginsActivity.this)
                                    .createSimpleBulletin(
                                            R.raw.error,
                                            LocaleController.getString(R.string.ErrorOccurred),
                                            LocaleController.getString(R.string.Copy),
                                            () -> {
                                                if (AndroidUtilities.addToClipboard(Log.getStackTraceString(e))) {
                                                    BulletinFactory.of(PluginsActivity.this).createCopyBulletin(LocaleController.getString(R.string.TextCopied)).show();
                                                }
                                            })
                                    .show();
                        });
                    }
                });
            }
        }
        super.onActivityResultFragment(requestCode, resultCode, data);
    }

    private void updateSearchVisibility(boolean animated) {
        // the glass pill animates the button in place and resizes around it
        final boolean visible = ExteraConfig.pluginsEngine && !PluginsController.getInstance().plugins.isEmpty();
        if (searchItem instanceof SimpleActionBarMenuItem) {
            ((SimpleActionBarMenuItem) searchItem).setShown(visible, animated);
        }
    }

    /** Toggles the list translation and keeps the header entry in sync with it. */
    private void togglePluginListTranslation() {
        final boolean enabled = !NaConfig.INSTANCE.getPluginListTranslation().Bool();
        NaConfig.INSTANCE.getPluginListTranslation().setConfigBool(enabled);
        if (enabled) {
            // observe first: the rows request their translations while the adapter rebinds
            observeTranslateSessions();
            translateRebindPending = true;
            updateTranslateButton();
            if (listView != null) {
                rebindPluginList();
                waitForListRebind();
            } else {
                translateRebindPending = false;
                updateTranslateButton();
            }
        } else {
            cancelRebindWait();
            translateRebindPending = false;
            stopObservingTranslateSessions();
            updateTranslateButton();
            rebindPluginList();
        }
    }

    /**
     * Re-binds the rows so they pick up the translation setting. The diff of the adapter sees no
     * change (the plugin objects and their flags stay the same), so the update alone would leave
     * the bound cells with the old setting.
     */
    private void rebindPluginList() {
        if (listView == null) {
            return;
        }
        listView.adapter.update(true);
        listView.adapter.notifyDataSetChanged();
    }

    /**
     * Reflects the list translation on the header entry: the translate icon while it is off, the
     * undo icon while it is on, and the spinner while the list is rebinding or a batch is in flight.
     */
    private void updateTranslateButton() {
        if (translateButton == null) {
            return;
        }
        final boolean enabled = NaConfig.INSTANCE.getPluginListTranslation().Bool();
        final boolean loading = enabled && (translateRebindPending || isAnyTranslateSessionLoading());
        translateButton.setState(enabled, loading);
        if (translateItem != null) {
            final int description = loading ? R.string.Loading
                    : enabled ? R.string.PluginsSettingsShowOriginal
                    : R.string.HihigramPluginListTranslation;
            translateItem.setContentDescription(LocaleController.getString(description));
        }
    }

    private boolean isAnyTranslateSessionLoading() {
        for (PluginSettingsTranslation session : translateSessions) {
            if (session.isLoading()) {
                return true;
            }
        }
        return false;
    }

    /** Listens to the translation sessions of the rows, so the spinner follows their batches. */
    private void observeTranslateSessions() {
        for (Plugin plugin : PluginsController.getInstance().plugins.values()) {
            final PluginSettingsTranslation session = PluginSettingsTranslation.of(plugin.getId());
            if (translateSessions.add(session)) {
                session.addListener(translateSessionListener);
            }
        }
    }

    private void stopObservingTranslateSessions() {
        for (PluginSettingsTranslation session : translateSessions) {
            session.removeListener(translateSessionListener);
        }
        translateSessions.clear();
    }

    /** Ends the rebind loading state after the next layout pass, which binds the rows. */
    private void waitForListRebind() {
        cancelRebindWait();
        if (listView == null) {
            translateRebindPending = false;
            updateTranslateButton();
            return;
        }
        translateRebindListener = new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                final ViewTreeObserver observer = listView != null ? listView.getViewTreeObserver() : null;
                if (observer != null && observer.isAlive()) {
                    observer.removeOnPreDrawListener(this);
                }
                translateRebindListener = null;
                if (listView != null) {
                    // the rows are bound now: keep the spinner only while a batch is really in flight
                    listView.post(() -> {
                        translateRebindPending = false;
                        updateTranslateButton();
                    });
                } else {
                    translateRebindPending = false;
                    updateTranslateButton();
                }
                return true;
            }
        };
        listView.getViewTreeObserver().addOnPreDrawListener(translateRebindListener);
    }

    private void cancelRebindWait() {
        if (translateRebindListener != null && listView != null) {
            final ViewTreeObserver observer = listView.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnPreDrawListener(translateRebindListener);
            }
        }
        translateRebindListener = null;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (!searching) {
            items.add(createPluginsEngineItem());
            UItem runtimeIssueItem = createRuntimeIssueItem();
            if (runtimeIssueItem != null) {
                items.add(runtimeIssueItem);
            }
        }
        if (!ExteraConfig.pluginsEngine) {
            return;
        }

        Map<String, Plugin> plugins = new HashMap<>(PluginsController.getInstance().plugins);
        UItem topSpacer = UItem.asSpace(AndroidUtilities.dp(8));
        topSpacer.transparent = true;
        items.add(topSpacer);

        if (searching && !TextUtils.isEmpty(query)) {
            String lowered = query.toLowerCase();
            ArrayList<Plugin> filtered = new ArrayList<>();
            for (Plugin plugin : plugins.values()) {
                if (plugin != null && plugin.getName() != null && plugin.getName().toLowerCase().contains(lowered)) {
                    filtered.add(plugin);
                }
            }
            if (!filtered.isEmpty()) {
                for (Plugin plugin : filtered) {
                    addPluginItem(items, plugin);
                }
                return;
            }
            plugins.clear();
        }

        if (plugins.isEmpty()) {
            Context context = getContext() != null ? getContext() : fragmentView.getContext();
            View emptyView;
            if (searching) {
                EmptyPluginsView searchEmptyView = new EmptyPluginsView(context, getResourceProvider());
                MediaDataController.getInstance(UserConfig.selectedAccount).setPlaceholderImage(searchEmptyView.getBackupImageView(), "AnimatedEmojies", "ðŸ”Ž", "100_100");
                searchEmptyView.setText(LocaleController.getString(R.string.PluginsNotFound));
                emptyView = searchEmptyView;
            } else {
                emptyView = EmptyPluginsView.createChannelPrompt(context, currentAccount, getResourceProvider(), () -> {
                    Activity activity = getParentActivity();
                    if (activity != null) {
                        Browser.openUrl(activity, PluginsConstants.TRUSTED_PLUGINS_URL);
                    }
                });
            }
            items.add(UItem.asFullscreenCustom(emptyView, AndroidUtilities.dp(72) + org.telegram.ui.ActionBar.ActionBar.getCurrentActionBarHeight() + AndroidUtilities.statusBarHeight, true).setTransparent(true));
            return;
        }

        if (!ExteraConfig.pinnedPlugins.isEmpty()) {
            for (String pluginId : ExteraConfig.pinnedPlugins) {
                Plugin plugin = plugins.get(pluginId);
                if (plugin != null) {
                    addPluginItem(items, plugin);
                }
            }
        }

        ArrayList<Plugin> sorted = new ArrayList<>(plugins.values());
        SharedPreferences pluginPrefs = PluginsController.getInstance().getPreferences();
        String sortMode = pluginPrefs != null ? pluginPrefs.getString(PluginsConstants.KEY_PLUGINS_SORT_MODE, "name") : "name";
        boolean reversed = pluginPrefs != null && pluginPrefs.getBoolean(PluginsConstants.KEY_PLUGINS_SORT_REVERSED, false);
        Collections.sort(sorted, pluginComparator(sortMode));
        if (reversed) {
            Collections.reverse(sorted);
        }
        for (Plugin plugin : sorted) {
            if (!PluginsController.isPluginPinned(plugin.getId())) {
                addPluginItem(items, plugin);
            }
        }

        UItem bottomSpacer = UItem.asSpace(AndroidUtilities.dp(4));
        bottomSpacer.transparent = true;
        items.add(bottomSpacer);
    }

    private Comparator<Plugin> pluginComparator(String mode) {
        Comparator<Plugin> byName = (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(
                a.getDisplayName() != null ? a.getDisplayName() : "",
                b.getDisplayName() != null ? b.getDisplayName() : "");
        if ("date".equals(mode) || "size".equals(mode)) {
            final Map<String, Long> values = new HashMap<>();
            for (Plugin plugin : PluginsController.getInstance().plugins.values()) {
                String path = PluginsController.getInstance().getPluginPath(plugin.getId());
                File file = path != null ? new File(path) : null;
                values.put(plugin.getId(), file == null ? 0L : ("date".equals(mode) ? file.lastModified() : file.length()));
            }
            return (a, b) -> {
                int compare = Long.compare(values.getOrDefault(b.getId(), 0L), values.getOrDefault(a.getId(), 0L));
                return compare != 0 ? compare : byName.compare(a, b);
            };
        }
        if ("author".equals(mode)) {
            return (a, b) -> {
                int compare = String.CASE_INSENSITIVE_ORDER.compare(
                        a.getAuthor() != null ? a.getAuthor() : "", b.getAuthor() != null ? b.getAuthor() : "");
                return compare != 0 ? compare : byName.compare(a, b);
            };
        }
        if ("status".equals(mode)) {
            return (a, b) -> {
                int compare = Boolean.compare(b.isEnabled(), a.isEnabled());
                return compare != 0 ? compare : byName.compare(a, b);
            };
        }
        return byName;
    }

    private void showSortDialog() {
        SharedPreferences preferences = PluginsController.getInstance().getPreferences();
        if (preferences == null || getParentActivity() == null) {
            return;
        }
        boolean reversed = preferences.getBoolean(PluginsConstants.KEY_PLUGINS_SORT_REVERSED, false);
        CharSequence[] items = new CharSequence[]{
                LocaleController.getString(R.string.HihigramPluginsSortByName),
                LocaleController.getString(R.string.HihigramPluginsSortByDate),
                LocaleController.getString(R.string.HihigramPluginsSortBySize),
                LocaleController.getString(R.string.HihigramPluginsSortByAuthor),
                LocaleController.getString(R.string.HihigramPluginsSortByStatus),
                LocaleController.getString(R.string.HihigramPluginsSortReverse) + ": " + (reversed ? "ON" : "OFF"),
                LocaleController.getString(R.string.HihigramPluginsSortCompact) + ": " + (ExteraConfig.pluginsCompactView ? "ON" : "OFF")
        };
        new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(LocaleController.getString(R.string.HihigramPluginsSortTitle))
                .setItems(items, (dialog, which) -> {
                    SharedPreferences.Editor editor = preferences.edit();
                    if (which <= 4) {
                        editor.putString(PluginsConstants.KEY_PLUGINS_SORT_MODE,
                                new String[]{"name", "date", "size", "author", "status"}[which]);
                    } else if (which == 5) {
                        editor.putBoolean(PluginsConstants.KEY_PLUGINS_SORT_REVERSED, !reversed);
                    } else {
                        ExteraConfig.pluginsCompactView = !ExteraConfig.pluginsCompactView;
                        editor.putBoolean("pluginsCompactView", ExteraConfig.pluginsCompactView);
                    }
                    editor.apply();
                    listView.adapter.update(true);
                    if (which >= 5) {
                        showSortDialog();
                    }
                })
                .show();
    }

    private void showRequirementsDialog(Plugin plugin) {
        if (getParentActivity() == null || plugin == null) {
            return;
        }
        final List<String> ids = new ArrayList<>(plugin.getRequires().keySet());
        CharSequence[] items = new CharSequence[ids.size()];
        final List<Runnable> actions = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            final String id = ids.get(i);
            String[] spec = plugin.getRequires().get(id);
            String minVersion = spec != null ? spec[0] : null;
            final String url = spec != null ? spec[1] : null;
            Plugin installed = PluginsController.getInstance().getPlugin(id);
            String state;
            Runnable action = null;
            if (installed == null) {
                state = "missing";
                if (!TextUtils.isEmpty(url)) {
                    action = () -> Browser.openUrl(getParentActivity(), url);
                }
            } else if (!installed.isEnabled()) {
                state = "disabled";
                action = () -> PluginsController.getInstance().setPluginEnabled(id, true, null);
            } else if (!TextUtils.isEmpty(minVersion)
                    && !PythonPluginsEngine.matchesVersionRequirement(installed.getVersion(), ">=" + minVersion)) {
                state = "outdated: " + installed.getVersion() + " < " + minVersion;
                if (!TextUtils.isEmpty(url)) {
                    action = () -> Browser.openUrl(getParentActivity(), url);
                }
            } else {
                state = "installed";
            }
            items[i] = id + "  â€¢  " + state;
            actions.add(action);
        }
        new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle("Requirements")
                .setItems(items, (dialog, which) -> {
                    Runnable action = actions.get(which);
                    if (action != null) {
                        action.run();
                    }
                })
                .setNegativeButton(LocaleController.getString(R.string.Close), null)
                .show();
    }

    private void reviewWithAi(Plugin plugin) {
        if (plugin == null || getParentActivity() == null) {
            return;
        }
        PluginsController.runOnPluginsQueue(() -> {
            String source = readPluginSource(plugin);
            AndroidUtilities.runOnUIThread(() -> {
                if (fragmentView == null || getParentActivity() == null) {
                    return;
                }
                if (TextUtils.isEmpty(source)) {
                    BulletinFactory.of(this)
                            .createSimpleBulletin(R.raw.info, "No readable source to review")
                            .show();
                    return;
                }
                String prompt = "Review this Hihigram/Telegram Android plugin source for security, "
                        + "privacy and correctness issues. Summarize the risks and point at the exact lines.\n\n"
                        + source;
                new com.exteragram.messenger.ai.ui.GenerateFromMessageBottomSheet(
                        prompt, null, this, getParentActivity(), data -> {
                }).show();
            });
        });
    }

    private String readPluginSource(Plugin plugin) {
        try {
            File file = PythonPluginsEngine.INSTANCE.getPluginMainFile(plugin.getId());
            if (file == null || !file.isFile()) {
                return null;
            }
            int limit = 48 * 1024;
            try (InputStream input = new java.io.FileInputStream(file)) {
                byte[] buffer = new byte[Math.min(limit, (int) Math.max(1, file.length()))];
                int offset = 0;
                int read;
                while (offset < buffer.length && (read = input.read(buffer, offset, buffer.length - offset)) != -1) {
                    offset += read;
                }
                return new String(buffer, 0, offset, java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            FileLog.e("Failed to read plugin source for AI review", t);
            return null;
        }
    }

    private void addPluginItem(ArrayList<UItem> items, Plugin plugin) {
        items.add(createPluginItem(plugin));
        UItem spacer = UItem.asSpace(AndroidUtilities.dp(8));
        spacer.transparent = true;
        items.add(spacer);
    }

    private UItem createPluginsEngineItem() {
        return UItem.asRippleCheck(BUTTON_TOGGLE_ENGINE, LocaleController.getString(R.string.EnablePluginsEngine))
                .setChecked(ExteraConfig.pluginsEngine);
    }

    private UItem createRuntimeIssueItem() {
        String issue = PluginsController.getPluginRuntimeIssue();
        if (TextUtils.isEmpty(issue) || "disabled".equals(issue) || "unsupported".equals(issue)) {
            return null;
        }
        CharSequence text;
        if ("safe_mode".equals(issue)) {
            return UItem.asButton(BUTTON_SAFE_MODE, R.drawable.msg_warning,
                    PluginsController.getSafeModeStatusText());
        } else if ("native_runtime_unavailable".equals(issue)) {
            text = LocaleController.getString(R.string.PluginsNativeRuntimeUnavailable);
        } else if ("python_runtime_unavailable".equals(issue)) {
            text = LocaleController.getString(R.string.PluginsPythonRuntimeUnavailable);
        } else {
            return null;
        }
        return UItem.asShadow(text);
    }

    private UItem createPluginItem(final Plugin plugin) {
        return PluginCell.Factory.of(plugin, new PluginCellDelegate() {
            @Override
            public void sharePlugin() {
                PluginsController.PluginsEngine engine = PluginsController.getInstance().getPluginEngine(plugin.getId());
                if (engine != null) {
                    engine.sharePlugin(plugin.getId());
                }
            }

            @Override
            public void openInExternalApp() {
                PluginsController.PluginsEngine engine = PluginsController.getInstance().getPluginEngine(plugin.getId());
                if (engine != null) {
                    engine.openInExternalApp(plugin.getId());
                }
            }

            @Override
            public void deletePlugin() {
                if (plugin.isNotResponding()) {
                    PluginsWatchdog.showNotRespondingAlert(plugin);
                    return;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                        .setTitle(LocaleController.getString(R.string.PluginDelete))
                        .setMessage(AndroidUtilities.replaceTags(LocaleController.formatString(R.string.PluginDeleteInfo, plugin.getName())))
                        .setPositiveButton(LocaleController.getString(R.string.Delete), new AlertDialog.OnButtonClickListener() {
                            @Override
                            public void onClick(AlertDialog alertDialog, int which) {
                                PluginsController.getInstance().deletePlugin(plugin.getId(), new Utilities.Callback<String>() {
                                    @Override
                                    public void run(final String error) {
                                        AndroidUtilities.runOnUIThread(new Runnable() {
                                            @Override
                                            public void run() {
                                                if (fragmentView == null) {
                                                    return;
                                                }
                                                updateSearchVisibility(true);
                                                listView.adapter.update(true);
                                                if (error != null) {
                                                    BulletinFactory.of(PluginsActivity.this).createSimpleBulletin(R.raw.error, error).show();
                                                }
                                            }
                                        });
                                    }
                                });
                            }
                        })
                        .setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                AlertDialog dialog = builder.create();
                showDialog(dialog);
                TextView textView = (TextView) dialog.getButton(-1);
                if (textView != null) {
                    textView.setTextColor(Theme.getColor(Theme.key_text_RedBold, getResourceProvider()));
                }
            }

            @Override
            public void togglePlugin() {
                if (plugin.isNotResponding()) {
                    PluginsWatchdog.showNotRespondingAlert(plugin);
                    return;
                }
                final String pluginId = plugin.getId();
                if (isSwitchingEngineState || !togglingPlugins.add(pluginId)) {
                    return;
                }
                final boolean enabled = !plugin.isEnabled();
                PluginsController.getInstance().setPluginEnabled(pluginId, enabled, error -> AndroidUtilities.runOnUIThread(() -> {
                    togglingPlugins.remove(pluginId);
                    if (fragmentView == null || listView == null) {
                        return;
                    }
                    listView.adapter.update(true);
                    if (error != null) {
                        BulletinFactory.of(PluginsActivity.this)
                                .createSimpleBulletin(
                                        R.raw.error,
                                        LocaleController.formatString(enabled ? R.string.PluginEnableError : R.string.PluginDisableError, plugin.getName()),
                                        LocaleController.getString(R.string.Copy),
                                        () -> {
                                            if (AndroidUtilities.addToClipboard(error)) {
                                                BulletinFactory.of(PluginsActivity.this).createCopyBulletin(LocaleController.getString(R.string.TextCopied)).show();
                                            }
                                        })
                                .show();
                    } else if (enabled && ExteraConfig.pluginsSafeMode) {
                        BulletinFactory.of(PluginsActivity.this)
                                .createSimpleBulletin(R.raw.error, PluginsController.getSafeModeStatusText())
                                .show();
                    }
                }));
            }

            @Override
            public void openPluginSettings() {
                if (!PluginsController.getInstance().hasPluginSettings(plugin.getId())) {
                    return;
                }
                PluginsController.setPluginNew(plugin.getId(), false);
                PluginsController.PluginsEngine engine = PluginsController.getInstance().getPluginEngine(plugin.getId());
                if (engine != null) {
                    engine.openPluginSettings(plugin, PluginsActivity.this);
                }
            }

            @Override
            public void pinPlugin(View view) {
                boolean pinned = PluginsController.isPluginPinned(plugin.getId());
                PluginsController.setPluginPinned(plugin.getId(), !pinned);
                if (view instanceof PluginCell) {
                    ((PluginCell) view).setPinned(!pinned);
                }
                listView.adapter.update(true);
                listView.smoothScrollToPosition(0);
            }

            @Override
            public boolean canOpenInExternalApp() {
                PluginsController.PluginsEngine engine = PluginsController.getInstance().getPluginEngine(plugin.getId());
                return engine != null && engine.canOpenInExternalApp();
            }
        });
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item != null && item.id == BUTTON_TOGGLE_ENGINE) {
            togglePluginsEngine(view, item);
        } else if (item != null && item.id == BUTTON_SAFE_MODE) {
            PluginsController.disableSafeMode();
            PluginsController.getInstance().restart();
            listView.adapter.update(true);
        }
    }

    private void togglePluginsEngine(View view, UItem item) {
        if (isSwitchingEngineState) {
            return;
        }
        isSwitchingEngineState = true;
        ExteraConfig.pluginsEngine = !ExteraConfig.pluginsEngine;
        SharedPreferences.Editor editor = ExteraConfig.editor;
        editor.putBoolean("pluginsEngine", ExteraConfig.pluginsEngine).apply();
        if (item != null) {
            item.checked = ExteraConfig.pluginsEngine;
        }
        if (view instanceof TextCheckCell) {
            TextCheckCell textCheckCell = (TextCheckCell) view;
            textCheckCell.setChecked(ExteraConfig.pluginsEngine);
            textCheckCell.setBackgroundColorAnimated(
                    ExteraConfig.pluginsEngine,
                    Theme.getColor(
                            ExteraConfig.pluginsEngine ? Theme.key_windowBackgroundChecked : Theme.key_windowBackgroundUnchecked,
                            getResourceProvider()));
        }

        Runnable onComplete = new Runnable() {
            @Override
            public void run() {
                AndroidUtilities.runOnUIThread(new Runnable() {
                    @Override
                    public void run() {
                        if (fragmentView == null) {
                            return;
                        }
                        if (searching) {
                            simpleActionBar.closeSearchField();
                        }
                        updateSearchVisibility(true);
                        listView.adapter.update(true);
                        isSwitchingEngineState = false;
                    }
                });
            }
        };
        if (ExteraConfig.pluginsEngine) {
            PluginsController.getInstance().init(onComplete);
        } else {
            PluginsController.getInstance().shutdown(onComplete);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item != null && item.object instanceof Plugin plugin) {
            org.telegram.ui.Components.ItemOptions options = org.telegram.ui.Components.ItemOptions.makeOptions(this, view)
                    .add(R.drawable.menu_sort_value, LocaleController.getString(R.string.HihigramPluginsSortTitle), this::showSortDialog)
                    .add(R.drawable.msg_copy, LocaleController.getString(R.string.HihigramPluginMenuCopyId), () -> {
                        if (AndroidUtilities.addToClipboard(plugin.getId())) {
                            BulletinFactory.of(this).createCopyBulletin(LocaleController.getString(R.string.TextCopied)).show();
                        }
                    })
                    .add(R.drawable.msg_retry, LocaleController.getString(R.string.HihigramPluginMenuReload), () ->
                            PluginsController.getInstance().reloadPlugin(plugin.getId(), () -> {
                                if (listView != null) {
                                    listView.adapter.update(true);
                                }
                            }))
                    .add(R.drawable.msg_permissions, LocaleController.getString(R.string.PluginPermissionsTitle), () -> presentFragment(new app.exteraless.plugins.ui.PluginPermissionsActivity(plugin.getId())))
                    .add(R.drawable.msg_log, LocaleController.getString(R.string.PluginActivityLog), () -> presentFragment(new app.exteraless.plugins.ui.PluginActivityLogActivity(plugin.getId())));
            if (!plugin.getRequires().isEmpty()) {
                options.add(R.drawable.msg_info, "Requirements", () -> showRequirementsDialog(plugin));
            }
            options.add(R.drawable.magic_stick, "Review with AI", () -> reviewWithAi(plugin));
            options.show();
            return true;
        }
        return false;
    }

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.pluginsUpdated);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.reloadInterface);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.pluginIsNotResponding);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        cancelRebindWait();
        stopObservingTranslateSessions();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.pluginsUpdated);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.reloadInterface);
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.pluginIsNotResponding);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.pluginsUpdated) {
            updateSearchVisibility(true);
            if (NaConfig.INSTANCE.getPluginListTranslation().Bool()) {
                // new plugins bring new translation sessions the spinner has to follow
                observeTranslateSessions();
                updateTranslateButton();
            }
            listView.adapter.update(true);
        } else if (id == NotificationCenter.reloadInterface) {
            listView.invalidateViews();
        } else if (id == NotificationCenter.pluginIsNotResponding) {
            listView.adapter.update(true);
        }
    }

}