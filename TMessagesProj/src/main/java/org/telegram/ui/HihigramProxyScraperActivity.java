package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ActionBar.ThemeDescription;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.utils.proxy.ProxySettings;

import java.util.ArrayList;
import java.util.HashSet;

import tw.nekomimi.nekogram.proxy.HihigramProxyScraper;
import xyz.nextalone.nagram.NaConfig;

/**
 * Shows MTProto proxies shared in the public @ProxyMTProto channel and lets
 * the user save/enable them with one tap.
 */
public class HihigramProxyScraperActivity extends BaseFragment {

    private static final int ROW_INFO = 0;
    private static final int ROW_FETCH = 1;
    private static final int ROW_STATUS = 2;
    private static final int ROW_HEADER = 3;
    private static final int ROW_PROXIES_START = 4;

    private static final int TYPE_INFO = 0;
    private static final int TYPE_FETCH = 1;
    private static final int TYPE_HEADER = 2;
    private static final int TYPE_PROXY = 3;

    private static final int STATUS_NONE = 0;
    private static final int STATUS_LOADING = 1;
    private static final int STATUS_EMPTY = 2;
    private static final int STATUS_ERROR = 3;
    private static final int STATUS_DISABLED = 4;

    private ListAdapter listAdapter;
    private RecyclerListView listView;

    private final ArrayList<ProxySettings> proxies = new ArrayList<>();
    private final HashSet<ProxySettings> added = new HashSet<>();
    private int status = STATUS_NONE;
    private String errorText;
    private boolean loading;
    private int rowCount = ROW_PROXIES_START;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonDrawable(new BackDrawable(false));
        simpleActionBar.setTitle(LocaleController.getString(R.string.HihigramProxyScraper));
        simpleActionBar.setActionBarMenuOnItemClick(new org.telegram.ui.ActionBar.ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        listAdapter = new ListAdapter(context);
        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;
        ThemeBind.backgroundColor(frameLayout, Theme.key_windowBackgroundGray, getResourceProvider());

        listView = new RecyclerListView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        listView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        listView.setAdapter(listAdapter);
        listView.setVerticalScrollBarEnabled(false);
        listView.setClipToPadding(false);
        listView.setOnItemClickListener((view, position, x, y) -> {
            if (position == ROW_FETCH) {
                fetch();
            } else if (position >= ROW_PROXIES_START && position < rowCount) {
                addProxy(proxies.get(position - ROW_PROXIES_START));
            }
        });
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, Gravity.TOP));


        if (!NaConfig.INSTANCE.getHihigramProxyScraper().Bool()) {
            status = STATUS_DISABLED;
            updateRows();
        } else {
            fetch();
        }
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        if (listView != null) {
            listView.setPadding(left, listView.getPaddingTop(), right, listView.getPaddingBottom());
            listView.setClipToPadding(false);
        }
    }

    private void fetch() {
        if (!NaConfig.INSTANCE.getHihigramProxyScraper().Bool()) {
            status = STATUS_DISABLED;
            updateRows();
            return;
        }
        if (loading) {
            return;
        }
        loading = true;
        status = STATUS_LOADING;
        errorText = null;
        updateRows();

        final int limit = NaConfig.INSTANCE.getHihigramProxyFetchLimit().Int();
        HihigramProxyScraper.fetch(currentAccount, limit, new HihigramProxyScraper.Callback() {
            @Override
            public void onSuccess(ArrayList<ProxySettings> found, int scannedMessages) {
                loading = false;
                proxies.clear();
                proxies.addAll(found);
                status = proxies.isEmpty() ? STATUS_EMPTY : STATUS_NONE;
                errorText = null;
                updateRows();
            }

            @Override
            public void onError(String error) {
                loading = false;
                status = STATUS_ERROR;
                errorText = error;
                updateRows();
            }
        });
    }

    private boolean isAdded(ProxySettings settings) {
        for (SharedConfig.ProxyInfo info : SharedConfig.proxyList) {
            if (info != null && settings.equals(info.settings)) {
                return true;
            }
        }
        return added.contains(settings);
    }

    private void addProxy(ProxySettings settings) {
        if (settings == null) {
            return;
        }
        final SharedConfig.ProxyInfo info = new SharedConfig.ProxyInfo(settings);
        SharedConfig.currentProxy = SharedConfig.addProxy(info);
        SharedConfig.saveProxyList();

        final SharedPreferences.Editor editor = MessagesController.getGlobalMainSettings().edit();
        settings.toSharedPreferences(editor);
        editor.putBoolean("proxy_enabled", true);
        editor.commit();

        ConnectionsManager.setProxySettings(true, settings);
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.proxySettingsChanged);
        added.add(settings);
        updateRows();
    }

    private void updateRows() {
        rowCount = ROW_PROXIES_START + proxies.size();
        if (listAdapter != null) {
            listAdapter.notifyDataSetChanged();
        }
    }

    private class ListAdapter extends RecyclerListView.SelectionAdapter {

        private final Context context;

        ListAdapter(Context context) {
            this.context = context;
        }

        @Override
        public int getItemCount() {
            return rowCount;
        }

        @Override
        public int getItemViewType(int position) {
            if (position == ROW_INFO || position == ROW_STATUS) {
                return TYPE_INFO;
            } else if (position == ROW_FETCH) {
                return TYPE_FETCH;
            } else if (position == ROW_HEADER) {
                return TYPE_HEADER;
            }
            return TYPE_PROXY;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view;
            switch (viewType) {
                case TYPE_FETCH:
                    view = new TextSettingsCell(context);
                    break;
                case TYPE_HEADER:
                    view = new HeaderCell(context, 22);
                    break;
                case TYPE_PROXY:
                    view = new ProxyCell(context);
                    break;
                case TYPE_INFO:
                default:
                    view = new TextInfoPrivacyCell(context);
                    break;
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case TYPE_INFO: {
                    TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                    if (position == ROW_INFO) {
                        int limit = Math.max(1, NaConfig.INSTANCE.getHihigramProxyFetchLimit().Int());
                        cell.setText(LocaleController.formatString(R.string.HihigramProxyScraperInfo, limit));
                        cell.setVisibility(View.VISIBLE);
                    } else {
                        String text = null;
                        if (status == STATUS_LOADING) {
                            text = LocaleController.getString(R.string.HihigramProxyLoading);
                        } else if (status == STATUS_DISABLED) {
                            text = LocaleController.getString(R.string.HihigramProxyDisabled);
                        } else if (status == STATUS_EMPTY) {
                            text = LocaleController.getString(R.string.HihigramProxyEmpty);
                        } else if (status == STATUS_ERROR) {
                            text = LocaleController.getString(R.string.HihigramProxyError);
                            if (!TextUtils.isEmpty(errorText)) {
                                text += "\n" + errorText;
                            }
                        }
                        cell.setText(text);
                        cell.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
                    }
                    break;
                }
                case TYPE_FETCH: {
                    TextSettingsCell cell = (TextSettingsCell) holder.itemView;
                    cell.setIcon(0);
                    cell.setText(LocaleController.getString(proxies.isEmpty() ? R.string.HihigramProxyFetch : R.string.HihigramProxyRefresh), loading);
                    break;
                }
                case TYPE_HEADER: {
                    HeaderCell cell = (HeaderCell) holder.itemView;
                    cell.setText(LocaleController.getString(R.string.HihigramProxyFound) + "  (" + proxies.size() + ")");
                    break;
                }
                case TYPE_PROXY: {
                    ProxyCell cell = (ProxyCell) holder.itemView;
                    ProxySettings settings = proxies.get(position - ROW_PROXIES_START);
                    cell.setProxy(settings, isAdded(settings));
                    break;
                }
            }
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            int position = holder.getAdapterPosition();
            return position == ROW_FETCH || position >= ROW_PROXIES_START;
        }
    }

    private class ProxyCell extends LinearLayout {

        private final TextView serverView;
        private final TextView secretView;
        private final TextView actionView;
        private ProxySettings settings;

        ProxyCell(Context context) {
            super(context);
            setOrientation(LinearLayout.VERTICAL);
            int padding = AndroidUtilities.dp(13);
            setPadding(padding, AndroidUtilities.dp(10), padding, AndroidUtilities.dp(10));

            serverView = new TextView(context);
            serverView.setTextSize(16);
            serverView.setSingleLine(true);
            serverView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            ThemeBind.textColor(serverView, Theme.key_windowBackgroundWhiteBlackText);
            addView(serverView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

            secretView = new TextView(context);
            secretView.setTextSize(13);
            secretView.setSingleLine(true);
            secretView.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            ThemeBind.textColor(secretView, Theme.key_windowBackgroundWhiteGrayText2);
            addView(secretView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 3, 0, 0));

            actionView = new TextView(context);
            actionView.setTextSize(14);
            actionView.setPadding(0, AndroidUtilities.dp(6), 0, 0);
            addView(actionView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.END, 0, 3, 0, 0));
            actionView.setOnClickListener(v -> {
                if (settings != null) {
                    addProxy(settings);
                }
            });
        }

        void setProxy(ProxySettings settings, boolean added) {
            this.settings = settings;
            serverView.setText(settings.getAddress() + ":" + settings.getPort());
            secretView.setText(LocaleController.getString(R.string.HihigramProxySecret) + ": " + settings.getSecret());
            actionView.setText(LocaleController.getString(added ? R.string.HihigramProxySaved : R.string.HihigramProxyAdd));
            ThemeBind.textColor(actionView, added ? Theme.key_windowBackgroundWhiteGrayText2 : Theme.key_windowBackgroundWhiteBlueText);
        }
    }

    @Override
    public ArrayList<ThemeDescription> getThemeDescriptions() {
        ArrayList<ThemeDescription> descriptions = new ArrayList<>();
        descriptions.add(new ThemeDescription(listView, ThemeDescription.FLAG_CELLBACKGROUNDCOLOR,
                new Class[]{TextInfoPrivacyCell.class, TextSettingsCell.class, HeaderCell.class, ProxyCell.class},
                null, null, null, Theme.key_windowBackgroundWhite));
        return descriptions;
    }
}
