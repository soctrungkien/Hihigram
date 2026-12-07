package tw.nekomimi.nekogram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DocumentObject;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SvgHelper;
import org.telegram.utils.proxy.ProxySettings;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.LinkSpanDrawable;
import org.telegram.ui.Components.RecyclerListView;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import tw.nekomimi.nekogram.settings.BaseNekoSettingsActivity;
import tw.nekomimi.nekogram.ui.cells.HeaderCell;

public class DatacenterActivity extends BaseNekoSettingsActivity implements NotificationCenter.NotificationCenterDelegate {

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    private final int dcToHighlight;

    private int headerRow;
    private int header2Row;

    private int datacentersRow;
    private int datacenters2Row;

    private int mediaServersHeaderRow;
    private int mediaServers2Row;

    private int webServersHeaderRow;
    private int webServers2Row;

    /** Web/media hosts use TCP connect timing, not the SOCKS/MTProto proxy handshake. */
    private static class ServerInfo {

        final int id;
        final String label;
        final String target;
        final String address;
        final boolean showTarget;
        final int port = 443;

        long pingId;
        long ping;
        boolean checking;
        boolean available;
        long availableCheckTime;

        ServerInfo(int id, String label, String target) {
            this(id, label, target, true);
        }

        ServerInfo(int id, String label, String target, boolean showTarget) {
            this.id = id;
            this.label = label;
            this.target = target;
            this.address = hostFromUrl(target);
            this.showTarget = showTarget;
        }
    }

    private static String hostFromUrl(String target) {
        String host = target;
        int scheme = host.indexOf("://");
        if (scheme >= 0) {
            host = host.substring(scheme + 3);
        }
        int slash = host.indexOf('/');
        if (slash >= 0) {
            host = host.substring(0, slash);
        }
        int colon = host.indexOf(':');
        if (colon >= 0) {
            host = host.substring(0, colon);
        }
        return host;
    }

    private final ArrayList<ServerInfo> mediaServers = new ArrayList<>(5);
    private final ArrayList<ServerInfo> webServers = new ArrayList<>(15);
    private final Handler checkHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService serverChecks = Executors.newFixedThreadPool(4);
    private final ConcurrentHashMap<ServerInfo, Socket> checkingSockets = new ConcurrentHashMap<>();
    private final HashMap<Integer, Object> datacenterChecks = new HashMap<>();
    private volatile boolean checksDestroyed;

    public DatacenterActivity(int dcToHighlight) {
        super();
        this.dcToHighlight = dcToHighlight;

        mediaServers.add(new ServerInfo(101, "Media DC 1", "149.154.175.50"));
        mediaServers.add(new ServerInfo(102, "Media DC 2", "149.154.167.51"));
        mediaServers.add(new ServerInfo(103, "Media DC 3", "149.154.175.100"));
        mediaServers.add(new ServerInfo(104, "Media DC 4", "149.154.167.91"));
        mediaServers.add(new ServerInfo(105, "Media DC 5", "91.108.56.115"));

        webServers.add(new ServerInfo(201, "Telegram", "https://telegram.org"));
        webServers.add(new ServerInfo(202, "FAQ", "https://telegram.org/faq"));
        webServers.add(new ServerInfo(203, "Documentation", "https://core.telegram.org"));
        webServers.add(new ServerInfo(204, "Cloudflare", "https://1.1.1.1"));
        webServers.add(new ServerInfo(205, "GitHub", "https://github.com"));
        webServers.add(new ServerInfo(206, "Google DNS", "https://8.8.8.8"));
        webServers.add(new ServerInfo(207, "Telegram Core", "https://my.telegram.org"));
        webServers.add(new ServerInfo(208, "Translations", "https://translations.telegram.org"));
        webServers.add(new ServerInfo(209, "Contest", "https://contest.com"));
        webServers.add(new ServerInfo(210, "Ads", "https://ads.telegram.org"));
        webServers.add(new ServerInfo(211, "Gateway", "https://gateway.telegram.org"));
        webServers.add(new ServerInfo(212, "Telegraph", "https://telegra.ph"));
        webServers.add(new ServerInfo(213, "Fragment", "https://fragment.com"));
        webServers.add(new ServerInfo(214, "Quiz Directory", "https://quiz.directory"));
        webServers.add(new ServerInfo(215, "tg-badge", "https://project-33dtd.vercel.app", false));
    }

    @Override
    public View createView(Context context) {
        var view = super.createView(context);
        if (dcToHighlight != 0) {
            listView.highlightRow(() -> {
                layoutManager.scrollToPositionWithOffset(datacentersRow + dcToHighlight, AndroidUtilities.dp(60));
                return datacentersRow + dcToHighlight;
            });
        }
        return view;
    }

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.proxyCheckDone);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        checksDestroyed = true;
        checkHandler.removeCallbacksAndMessages(null);
        serverChecks.shutdownNow();
        for (Socket socket : checkingSockets.values()) {
            closeSocket(socket);
        }
        checkingSockets.clear();
        for (NekoConfig.DatacenterInfo info : NekoConfig.datacenterInfos) {
            if (datacenterChecks.containsKey(info.id)) {
                info.checking = false;
            }
        }
        datacenterChecks.clear();
        super.onFragmentDestroy();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.proxyCheckDone);
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        if (position > datacentersRow && position < datacenters2Row) {
            var datacenterInfo = NekoConfig.datacenterInfos.get(position - datacentersRow - 1);
            if (datacenterInfo.checking) {
                return;
            }
            checkDatacenter(datacenterInfo, true);
            return;
        }
        ServerInfo serverInfo = getServerInfo(position);
        if (serverInfo != null && !serverInfo.checking) {
            checkServer(serverInfo, true);
        }
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    @Override
    protected void updateRows() {
        super.updateRows();

        headerRow = rowCount++;
        header2Row = rowCount++;

        datacentersRow = rowCount++;
        rowCount += 5;
        datacenters2Row = rowCount++;

        mediaServersHeaderRow = rowCount++;
        rowCount += mediaServers.size();
        mediaServers2Row = rowCount++;

        webServersHeaderRow = rowCount++;
        rowCount += webServers.size();
        webServers2Row = rowCount++;

        for (var datacenterInfo : NekoConfig.datacenterInfos) {
            checkDatacenter(datacenterInfo, false);
        }
        for (var serverInfo : mediaServers) {
            checkServer(serverInfo, false);
        }
        for (var serverInfo : webServers) {
            checkServer(serverInfo, false);
        }
    }

    private ServerInfo getServerInfo(int position) {
        if (position > mediaServersHeaderRow && position < mediaServers2Row) {
            return mediaServers.get(position - mediaServersHeaderRow - 1);
        }
        if (position > webServersHeaderRow && position < webServers2Row) {
            return webServers.get(position - webServersHeaderRow - 1);
        }
        return null;
    }

    private int getServerPosition(ServerInfo info) {
        int index = mediaServers.indexOf(info);
        if (index >= 0) {
            return mediaServersHeaderRow + 1 + index;
        }
        index = webServers.indexOf(info);
        if (index >= 0) {
            return webServersHeaderRow + 1 + index;
        }
        return -1;
    }

    private ServerInfo findServerInfo(int id) {
        for (var info : mediaServers) {
            if (info.id == id) {
                return info;
            }
        }
        for (var info : webServers) {
            if (info.id == id) {
                return info;
            }
        }
        return null;
    }

    private void checkServer(ServerInfo info, boolean force) {
        if (info.checking) {
            return;
        }
        if (checksDestroyed || !force && info.availableCheckTime != 0 && SystemClock.elapsedRealtime() - info.availableCheckTime < 2 * 60 * 1000) {
            return;
        }
        info.checking = true;
        if (force && listAdapter != null) {
            int position = getServerPosition(info);
            if (position >= 0) {
                listAdapter.notifyItemChanged(position);
            }
        }
        final long generation = ++info.pingId;
        final Socket socket = new Socket();
        checkingSockets.put(info, socket);
        final Runnable timeout = () -> {
            if (info.checking && info.pingId == generation) {
                checkingSockets.remove(info, socket);
                closeSocket(socket);
                finishServerCheck(info, generation, -1);
            }
        };
        checkHandler.postDelayed(timeout, 25000);
        serverChecks.execute(() -> {
            long ping = -1;
            try {
                if (checksDestroyed || socket.isClosed()) {
                    return;
                }
                long started = SystemClock.elapsedRealtime();
                socket.connect(new InetSocketAddress(info.address, info.port), 4000);
                ping = Math.max(1, SystemClock.elapsedRealtime() - started);
            } catch (Exception ignored) {
            } finally {
                checkingSockets.remove(info, socket);
                closeSocket(socket);
            }
            final long result = ping;
            if (!checksDestroyed) {
                checkHandler.post(() -> {
                    checkHandler.removeCallbacks(timeout);
                    finishServerCheck(info, generation, result);
                });
            }
        });
    }

    private static void closeSocket(Socket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private void finishServerCheck(ServerInfo info, long generation, long ping) {
        if (checksDestroyed || !info.checking || info.pingId != generation) {
            return;
        }
        info.availableCheckTime = SystemClock.elapsedRealtime();
        info.checking = false;
        info.available = ping >= 0;
        info.ping = Math.max(0, ping);
        int position = getServerPosition(info);
        if (listAdapter != null && position >= 0) {
            listAdapter.notifyItemChanged(position);
        }
    }

    private void checkDatacenter(NekoConfig.DatacenterInfo datacenterInfo, boolean force) {
        if (datacenterInfo.checking) {
            return;
        }
        if (checksDestroyed || !force && datacenterInfo.availableCheckTime != 0 && SystemClock.elapsedRealtime() - datacenterInfo.availableCheckTime < 2 * 60 * 1000) {
            return;
        }
        datacenterInfo.checking = true;
        int position = datacentersRow + NekoConfig.datacenterInfos.indexOf(datacenterInfo) + 1;
        if (force && listAdapter != null) {
            listAdapter.notifyItemChanged(position);
        }
        final Object token = new Object();
        datacenterChecks.put(datacenterInfo.id, token);
        final Runnable timeout = () -> finishDatacenterCheck(datacenterInfo, token, -1);
        checkHandler.postDelayed(timeout, 30000);
        datacenterInfo.pingId = ConnectionsManager.getInstance(currentAccount).checkProxy(ProxySettings.builder().setAddress("ping.neko").setPort(datacenterInfo.id).build(), time -> AndroidUtilities.runOnUIThread(() -> {
            checkHandler.removeCallbacks(timeout);
            finishDatacenterCheck(datacenterInfo, token, time);
        }));
    }

    private void finishDatacenterCheck(NekoConfig.DatacenterInfo info, Object token, long ping) {
        if (checksDestroyed || datacenterChecks.get(info.id) != token) {
            return;
        }
        datacenterChecks.remove(info.id);
        info.availableCheckTime = SystemClock.elapsedRealtime();
        info.checking = false;
        info.available = ping >= 0;
        info.ping = Math.max(0, ping);
        if (listAdapter != null) {
            listAdapter.notifyItemChanged(datacentersRow + NekoConfig.datacenterInfos.indexOf(info) + 1);
        }
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.DatacenterStatus);
    }

    @Override
    protected boolean hasWhiteActionBar() {
        return false;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.proxyCheckDone && listAdapter != null && args.length > 1) {
            int infoId = (int) args[1];
            if (infoId > 0 && infoId <= NekoConfig.datacenterInfos.size()) {
                listAdapter.notifyItemChanged(datacentersRow + infoId);
                return;
            }
            ServerInfo serverInfo = findServerInfo(infoId);
            if (serverInfo != null) {
                int position = getServerPosition(serverInfo);
                if (position >= 0) {
                    listAdapter.notifyItemChanged(position);
                }
            }
        }
    }

    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            switch (holder.getItemViewType()) {
                case 1: {
                    if (position == datacenters2Row || position == mediaServers2Row || position == webServers2Row) {
                        holder.itemView.setBackground(Theme.getThemedDrawable(mContext, R.drawable.greydivider_bottom, getThemedColor(Theme.key_windowBackgroundGrayShadow)));
                    } else {
                        holder.itemView.setBackground(Theme.getThemedDrawable(mContext, R.drawable.greydivider, getThemedColor(Theme.key_windowBackgroundGrayShadow)));
                    }
                    break;
                }
                case 4: {
                    HeaderCell cell = (HeaderCell) holder.itemView;
                    if (position == mediaServersHeaderRow) {
                        cell.setText(getString(R.string.HihigramSpeedMediaServers));
                    } else if (position == webServersHeaderRow) {
                        cell.setText(getString(R.string.HihigramSpeedWebServices));
                    } else {
                        cell.setText(getString(R.string.DatacenterStatus));
                    }
                    break;
                }
                case Integer.MAX_VALUE: {
                    DatacenterCell cell = (DatacenterCell) holder.itemView;
                    if (position > datacentersRow && position < datacenters2Row) {
                        cell.setDC(NekoConfig.datacenterInfos.get(position - datacentersRow - 1), position + 1 != datacenters2Row);
                    } else {
                        ServerInfo serverInfo = getServerInfo(position);
                        if (serverInfo != null) {
                            int endRow = mediaServers.contains(serverInfo) ? mediaServers2Row : webServers2Row;
                            cell.setServer(serverInfo, position + 1 != endRow);
                        }
                    }
                    break;
                }
            }
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == Integer.MAX_VALUE - 1) {
                var headerCell = new DatacenterHeaderCell(mContext);
                applyRowBackground(headerCell);
                headerCell.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
                return new RecyclerListView.Holder(headerCell);
            } else if (viewType == Integer.MAX_VALUE) {
                var dcCell = new DatacenterCell(mContext);
                applyRowBackground(dcCell);
                dcCell.setLayoutParams(new RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
                return new RecyclerListView.Holder(dcCell);
            } else {
                return super.onCreateViewHolder(parent, viewType);
            }
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            var position = holder.getAdapterPosition();
            if (position > datacentersRow && position < datacenters2Row) {
                var datacenterInfo = NekoConfig.datacenterInfos.get(position - datacentersRow - 1);
                return !datacenterInfo.checking;
            }
            ServerInfo serverInfo = getServerInfo(position);
            if (serverInfo != null) {
                return !serverInfo.checking;
            }
            return super.isEnabled(holder);
        }

        @Override
        public int getItemViewType(int position) {
            if (position == header2Row || position == datacenters2Row || position == mediaServers2Row || position == webServers2Row) {
                return 1;
            } else if (position == datacentersRow || position == mediaServersHeaderRow || position == webServersHeaderRow) {
                return 4;
            } else if (position == headerRow) {
                return Integer.MAX_VALUE - 1;
            }
            return Integer.MAX_VALUE;
        }
    }

    private class DatacenterHeaderCell extends FrameLayout implements NotificationCenter.NotificationCenterDelegate {

        BackupImageView imageView;
        TextView textView;

        public DatacenterHeaderCell(@NonNull Context context) {
            super(context);
            imageView = new BackupImageView(context);
            addView(imageView, LayoutHelper.createFrame(120, 120, Gravity.CENTER_HORIZONTAL, 0, 16, 0, 0));

            imageView.setOnClickListener(view -> {
                if (imageView.getImageReceiver().getLottieAnimation() != null && !imageView.getImageReceiver().getLottieAnimation().isRunning()) {
                    imageView.getImageReceiver().getLottieAnimation().setCurrentFrame(0, false);
                    imageView.getImageReceiver().getLottieAnimation().restart();
                }
            });
            imageView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

            textView = new LinkSpanDrawable.LinksTextView(context, resourcesProvider);
            addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 36, 152, 36, 0));
            textView.setGravity(Gravity.CENTER_HORIZONTAL);
            textView.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            textView.setLinkTextColor(getThemedColor(Theme.key_windowBackgroundWhiteLinkText));
            textView.setHighlightColor(getThemedColor(Theme.key_windowBackgroundWhiteLinkSelection));
            textView.setMovementMethod(new AndroidUtilities.LinkMovementMethodMy());
            textView.setText(getSpannedString(R.string.DatacenterStatusAbout));

            setSticker();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(196), MeasureSpec.EXACTLY));
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            setSticker();
            NotificationCenter.getInstance(currentAccount).addObserver(this, NotificationCenter.diceStickersDidLoad);
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            NotificationCenter.getInstance(currentAccount).removeObserver(this, NotificationCenter.diceStickersDidLoad);
        }

        @Override
        public void didReceivedNotification(int id, int account, Object... args) {
            if (id == NotificationCenter.diceStickersDidLoad) {
                String name = (String) args[0];
                if (AndroidUtilities.STICKERS_PLACEHOLDER_PACK_NAME.equals(name)) {
                    setSticker();
                }
            }
        }

        private void setSticker() {
            TLRPC.Document document = null;
            TLRPC.TL_messages_stickerSet set;

            set = MediaDataController.getInstance(currentAccount).getStickerSetByName(AndroidUtilities.STICKERS_PLACEHOLDER_PACK_NAME);
            if (set == null) {
                set = MediaDataController.getInstance(currentAccount).getStickerSetByEmojiOrName(AndroidUtilities.STICKERS_PLACEHOLDER_PACK_NAME);
            }
            if (set != null && set.documents.size() >= 3) {
                document = set.documents.get(2);
            }

            SvgHelper.SvgDrawable svgThumb = null;
            if (document != null) {
                svgThumb = DocumentObject.getSvgThumb(document.thumbs, Theme.key_emptyListPlaceholder, 0.2f);
            }
            if (svgThumb != null) {
                svgThumb.overrideWidthAndHeight(512, 512);
            }

            if (document != null) {
                ImageLocation imageLocation = ImageLocation.getForDocument(document);
                imageView.setImage(imageLocation, "130_130", "tgs", svgThumb, set);
                imageView.getImageReceiver().setAutoRepeat(2);
            } else {
                MediaDataController.getInstance(currentAccount).loadStickersByEmojiOrName(AndroidUtilities.STICKERS_PLACEHOLDER_PACK_NAME, false, set == null);
            }
        }
    }

    public class DatacenterCell extends FrameLayout {

        private final TextView textView;
        private final TextView valueTextView;
        private NekoConfig.DatacenterInfo currentInfo;
        private ServerInfo currentServer;

        private boolean needDivider;

        public DatacenterCell(Context context) {
            super(context);

            textView = new TextView(context);
            textView.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
            textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            textView.setLines(1);
            textView.setMaxLines(1);
            textView.setSingleLine(true);
            textView.setEllipsize(TextUtils.TruncateAt.END);
            textView.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
            addView(textView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, (LocaleController.isRTL ? 56 : 21), 10, (LocaleController.isRTL ? 21 : 56), 0));

            valueTextView = new TextView(context);
            valueTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            valueTextView.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
            valueTextView.setLines(1);
            valueTextView.setMaxLines(1);
            valueTextView.setSingleLine(true);
            valueTextView.setCompoundDrawablePadding(AndroidUtilities.dp(6));
            valueTextView.setEllipsize(TextUtils.TruncateAt.END);
            valueTextView.setPadding(0, 0, 0, 0);
            addView(valueTextView, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.TOP, (LocaleController.isRTL ? 56 : 21), 35, (LocaleController.isRTL ? 21 : 56), 0));
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(64) + (needDivider ? 1 : 0), MeasureSpec.EXACTLY));
        }

        public void setDC(NekoConfig.DatacenterInfo info, boolean divider) {
            textView.setText(String.format(Locale.US, "DC%d %s, %s", info.id, getDCName(info.id), getDCLocation(info.id)));
            currentInfo = info;
            currentServer = null;
            needDivider = divider;
            setWillNotDraw(!needDivider);
            updateStatus();
        }

        public void setServer(ServerInfo info, boolean divider) {
            textView.setText(info.showTarget ? String.format(Locale.US, "%s (%s)", info.label, info.target) : info.label);
            currentInfo = null;
            currentServer = info;
            needDivider = divider;
            setWillNotDraw(!needDivider);
            updateStatus();
        }

        public void updateStatus() {
            boolean checking = currentServer != null ? currentServer.checking : currentInfo.checking;
            boolean available = currentServer != null ? currentServer.available : currentInfo.available;
            long ping = currentServer != null ? currentServer.ping : currentInfo.ping;
            int colorKey;
            if (checking) {
                valueTextView.setText(getString(R.string.Checking));
                colorKey = Theme.key_windowBackgroundWhiteGrayText2;
            } else if (available) {
                if (ping >= 1000) {
                    valueTextView.setText(String.format("%s, %s", getString(R.string.SpeedSlow), LocaleController.formatString(R.string.Ping, ping)));
                    colorKey = Theme.key_windowBackgroundWhiteRedText4;
                } else if (ping != 0) {
                    valueTextView.setText(String.format("%s, %s", getString(R.string.Available), LocaleController.formatString(R.string.Ping, ping)));
                    colorKey = Theme.key_windowBackgroundWhiteGreenText;
                } else {
                    valueTextView.setText(getString(R.string.Available));
                    colorKey = Theme.key_windowBackgroundWhiteGreenText;
                }
            } else {
                valueTextView.setText(getString(R.string.Unavailable));
                colorKey = Theme.key_windowBackgroundWhiteRedText4;
            }
            valueTextView.setTag(colorKey);
            valueTextView.setTextColor(getThemedColor(colorKey));
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            if (needDivider) {
                canvas.drawLine(LocaleController.isRTL ? 0 : AndroidUtilities.dp(20), getMeasuredHeight() - 1, getMeasuredWidth() - (LocaleController.isRTL ? AndroidUtilities.dp(20) : 0), getMeasuredHeight() - 1, Theme.dividerPaint);
            }
        }
    }

    public static String getDCLocation(int dc) {
        return switch (dc) {
            case 1, 3 -> "Miami";
            case 2, 4 -> "Amsterdam";
            case 5 -> "Singapore";
            default -> "Unknown";
        };
    }

    public static String getDCName(int dc) {
        return switch (dc) {
            case 1 -> "Pluto";
            case 2 -> "Venus";
            case 3 -> "Aurora";
            case 4 -> "Vesta";
            case 5 -> "Flora";
            default -> "Unknown";
        };
    }

}
