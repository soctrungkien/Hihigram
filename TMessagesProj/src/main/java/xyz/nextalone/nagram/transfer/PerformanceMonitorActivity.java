package xyz.nextalone.nagram.transfer;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SectionsScrollView;

/** Navigation-only monitor: no global service or permanent performance-monitor ticker. */
public final class PerformanceMonitorActivity extends BaseFragment {
    private SectionsScrollView scrollView;
    private TextView cpuValue;
    private TextView javaValue;
    private TextView nativeValue;
    private TextView pssValue;
    private TextView rxValue;
    private TextView txValue;
    private HandlerThread sampleThread;
    private Handler worker;
    private final Handler ui = new Handler(android.os.Looper.getMainLooper());
    private volatile boolean sampling;
    private volatile int sampleGeneration;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setTitle(LocaleController.getString(R.string.HihigramTransferMonitorTitle));
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        FrameLayout root = new FrameLayout(context);
        fragmentView = root;
        ThemeBind.backgroundColor(root, Theme.key_windowBackgroundGray, getResourceProvider());
        SectionsScrollView.SectionsLinearLayout content = new SectionsScrollView.SectionsLinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        scrollView = new SectionsScrollView(context, content, getResourceProvider());
        scrollView.setDrawBackground(true);
        scrollView.setFillViewport(true);
        root.addView(scrollView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        scrollView.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addExplanation(content, R.string.HihigramTransferMonitorScope);
        cpuValue = addMetric(content, R.string.HihigramTransferAppCpu);
        javaValue = addMetric(content, R.string.HihigramTransferJavaHeap);
        nativeValue = addMetric(content, R.string.HihigramTransferNativeHeap);
        pssValue = addMetric(content, R.string.HihigramTransferPss);
        addExplanation(content, R.string.HihigramTransferMemoryExplanation);
        rxValue = addMetric(content, R.string.HihigramTransferAppRx);
        txValue = addMetric(content, R.string.HihigramTransferAppTx);
        addExplanation(content, R.string.HihigramTransferNetworkExplanation);
        if (!isPaused()) {
            startSampling();
        }
        return root;
    }

    @Override
    protected SectionsScrollView getScrollViewForSimpleGlass() {
        return scrollView;
    }

    private TextView addMetric(LinearLayout content, int title) {
        Context context = content.getContext();
        // Keep each metric atomic: SectionsScrollView flattens full-width vertical
        // LinearLayouts, otherwise its background follows the text instead of the card.
        FrameLayout card = new FrameLayout(context);
        LinearLayout labels = new LinearLayout(context);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(14), AndroidUtilities.dp(16), AndroidUtilities.dp(14));
        card.addView(labels, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        TextView name = new TextView(context);
        name.setText(LocaleController.getString(title));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setGravity(Gravity.START);
        ThemeBind.textColor(name, Theme.key_windowBackgroundWhiteGrayText2, getResourceProvider());
        labels.addView(name, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        TextView value = new TextView(context);
        value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        value.setTypeface(AndroidUtilities.bold());
        value.setFontFeatureSettings("tnum");
        value.setText(LocaleController.getString(R.string.HihigramTransferMeasuring));
        value.setGravity(Gravity.START);
        value.setTextIsSelectable(true);
        ThemeBind.textColor(value, Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
        labels.addView(value, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 6, 0, 0));
        content.addView(card, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return value;
    }

    private void addExplanation(LinearLayout content, int text) {
        TextView explanation = new TextView(content.getContext());
        explanation.setText(LocaleController.getString(text));
        explanation.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        explanation.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(12), AndroidUtilities.dp(8), AndroidUtilities.dp(12));
        explanation.setGravity(Gravity.START);
        explanation.setTag(RecyclerListView.TAG_NOT_SECTION);
        ThemeBind.textColor(explanation, Theme.key_windowBackgroundWhiteGrayText2, getResourceProvider());
        content.addView(explanation, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
    }

    @Override
    public void onResume() {
        super.onResume();
        startSampling();
    }

    @Override
    public void onPause() {
        stopSampling();
        super.onPause();
    }

    @Override
    public void onFragmentDestroy() {
        stopSampling();
        super.onFragmentDestroy();
    }

    @Override
    public void clearViews() {
        stopSampling();
        super.clearViews();
        scrollView = null;
        cpuValue = javaValue = nativeValue = pssValue = rxValue = txValue = null;
    }

    private void startSampling() {
        if (sampling || cpuValue == null || isPaused() || isFinished) {
            return;
        }
        sampling = true;
        final int generation = ++sampleGeneration;
        cpuValue.setText(LocaleController.getString(R.string.HihigramTransferMeasuring));
        rxValue.setText(LocaleController.getString(R.string.HihigramTransferMeasuring));
        txValue.setText(LocaleController.getString(R.string.HihigramTransferMeasuring));
        sampleThread = new HandlerThread("HihigramPerformance", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        sampleThread.start();
        final Handler handler = worker = new Handler(sampleThread.getLooper());
        final AppPerformanceSampler sampler = new AppPerformanceSampler();
        sampler.reset();
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (!sampling || generation != sampleGeneration) {
                    return;
                }
                AppPerformanceSampler.Snapshot snapshot = sampler.sample();
                if (!sampling || generation != sampleGeneration) {
                    return;
                }
                ui.post(() -> {
                    if (sampling && generation == sampleGeneration && !isPaused() && !isFinished) {
                        display(snapshot);
                    }
                });
                if (sampling && generation == sampleGeneration) {
                    handler.postDelayed(this, 1000);
                }
            }
        });
    }

    private void stopSampling() {
        sampling = false;
        sampleGeneration++;
        if (worker != null) {
            worker.removeCallbacksAndMessages(null);
            worker = null;
        }
        ui.removeCallbacksAndMessages(null);
        if (sampleThread != null) {
            // quit(), not quitSafely(): no delayed sample can survive pause.
            sampleThread.quit();
            sampleThread = null;
        }
    }

    private void display(AppPerformanceSampler.Snapshot snapshot) {
        String unsupported = LocaleController.getString(R.string.HihigramTransferUnsupported);
        String measuring = LocaleController.getString(R.string.HihigramTransferMeasuring);
        cpuValue.setText(!snapshot.cpuSupported ? unsupported : snapshot.appCpuPercent < 0 ? measuring
                : TransferFormat.percent(snapshot.appCpuPercent));
        javaValue.setText(LocaleController.formatString(R.string.HihigramTransferJavaValues,
                TransferFormat.bytes(snapshot.javaUsedBytes), TransferFormat.bytes(snapshot.javaCommittedBytes),
                TransferFormat.bytes(snapshot.javaLimitBytes)));
        nativeValue.setText(snapshot.nativeUsedBytes < 0 ? unsupported : TransferFormat.bytes(snapshot.nativeUsedBytes));
        pssValue.setText(snapshot.pssBytes < 0 ? unsupported : TransferFormat.bytes(snapshot.pssBytes));
        rxValue.setText(!snapshot.rxSupported ? unsupported : snapshot.rxBytesPerSecond < 0 ? measuring
                : TransferFormat.rate(snapshot.rxBytesPerSecond));
        txValue.setText(!snapshot.txSupported ? unsupported : snapshot.txBytesPerSecond < 0 ? measuring
                : TransferFormat.rate(snapshot.txBytesPerSecond));
    }
}
