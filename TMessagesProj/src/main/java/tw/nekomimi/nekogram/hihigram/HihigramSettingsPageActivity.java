package tw.nekomimi.nekogram.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EmptyTextProgressView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Small data-driven settings page used by the Hihigram tools.
 * Subclasses describe rows in {@link #configure(PageBuilder)}; all values are
 * stored in {@link HihigramPrefs} under the supplied key.
 *
 * <p>The page also provides the shared Declutter Studio/P2 building blocks:
 * live search/filtering, dynamic rebuild, toast and prompt helpers.</p>
 */
public abstract class HihigramSettingsPageActivity extends BaseFragment {

    public interface Action {
        void run(HihigramSettingsPageActivity activity);
    }

    public interface TextCallback {
        void onText(String value);
    }

    protected abstract CharSequence getPageTitle();

    protected abstract void configure(PageBuilder page);

    private static final int ROW_HEADER = 0;
    private static final int ROW_INFO = 1;
    private static final int ROW_TOGGLE = 2;
    private static final int ROW_TEXT = 3;
    private static final int ROW_CHOICE = 4;
    private static final int ROW_ACTION = 5;

    protected static final class Row {
        int type;
        String key;
        String title;
        CharSequence subtitle;
        String defaultValue;
        String[] labels;
        String[] values;
        boolean numeric;
        boolean multiline;
        int iconResId;
        Action action;

        private static String cleanHeader(String title) {
            if (title == null) {
                return null;
            }
            String value = title.trim();
            if (value.endsWith(" section")) {
                value = value.substring(0, value.length() - " section".length()).trim();
            }
            return value;
        }

        /** Auto-generated placeholder descriptions add noise in the UI, so hide them. */
        private static CharSequence cleanSubtitle(CharSequence subtitle) {
            if (subtitle == null) {
                return null;
            }
            String value = subtitle.toString().trim();
            if (value.isEmpty()) {
                return null;
            }
            String lower = value.toLowerCase(Locale.ROOT);
            if (lower.startsWith("options for ") && value.endsWith(".")) {
                return null;
            }
            if (lower.startsWith("t\u00f9y ch\u1ecdn cho ") && value.endsWith(".")) {
                return null;
            }
            if (lower.endsWith(" information") || lower.endsWith(" section")) {
                return null;
            }
            return subtitle;
        }

        static Row header(String title) {
            Row row = new Row();
            row.type = ROW_HEADER;
            row.title = cleanHeader(title);
            return row;
        }

        static Row info(String text) {
            Row row = new Row();
            row.type = ROW_INFO;
            row.title = text;
            return row;
        }

        static Row toggle(String key, String title, String subtitle, boolean defaultValue) {
            Row row = new Row();
            row.type = ROW_TOGGLE;
            row.key = key;
            row.title = title;
            row.subtitle = cleanSubtitle(subtitle);
            row.defaultValue = String.valueOf(defaultValue);
            return row;
        }

        static Row text(String key, String title, String subtitle, String defaultValue) {
            Row row = new Row();
            row.type = ROW_TEXT;
            row.key = key;
            row.title = title;
            row.subtitle = cleanSubtitle(subtitle);
            row.defaultValue = defaultValue == null ? "" : defaultValue;
            return row;
        }

        static Row numeric(String key, String title, String subtitle, String defaultValue) {
            Row row = text(key, title, subtitle, defaultValue);
            row.numeric = true;
            return row;
        }

        static Row multiline(String key, String title, String subtitle, String defaultValue) {
            Row row = text(key, title, subtitle, defaultValue);
            row.multiline = true;
            return row;
        }

        static Row choice(String key, String title, String subtitle, String[] labels, String[] values, String defaultValue) {
            Row row = new Row();
            row.type = ROW_CHOICE;
            row.key = key;
            row.title = title;
            row.subtitle = cleanSubtitle(subtitle);
            row.labels = labels;
            row.values = values;
            row.defaultValue = defaultValue;
            return row;
        }

        static Row action(String title, String subtitle, int iconResId, Action action) {
            Row row = new Row();
            row.type = ROW_ACTION;
            row.title = title;
            row.subtitle = cleanSubtitle(subtitle);
            row.iconResId = iconResId;
            row.action = action;
            return row;
        }
    }

    public final class PageBuilder {
        private final List<Row> rows = new ArrayList<>();

        private PageBuilder() {
        }

        public PageBuilder header(String title) {
            rows.add(Row.header(title));
            return this;
        }

        public PageBuilder info(String text) {
            if (!TextUtils.isEmpty(text) && !isPlaceholderInfo(text)) {
                rows.add(Row.info(text));
            }
            return this;
        }

        public PageBuilder toggle(String key, String title, String subtitle, boolean defaultValue) {
            rows.add(Row.toggle(key, title, subtitle, defaultValue));
            return this;
        }

        public PageBuilder toggle(String key, String title, boolean defaultValue) {
            return toggle(key, title, null, defaultValue);
        }

        public PageBuilder text(String key, String title, String subtitle, String defaultValue) {
            rows.add(Row.text(key, title, subtitle, defaultValue));
            return this;
        }

        public PageBuilder text(String key, String title, String defaultValue) {
            return text(key, title, null, defaultValue);
        }

        public PageBuilder numeric(String key, String title, String subtitle, String defaultValue) {
            rows.add(Row.numeric(key, title, subtitle, defaultValue));
            return this;
        }

        public PageBuilder multiline(String key, String title, String subtitle, String defaultValue) {
            rows.add(Row.multiline(key, title, subtitle, defaultValue));
            return this;
        }

        public PageBuilder multiline(String key, String title, String defaultValue) {
            return multiline(key, title, null, defaultValue);
        }

        public PageBuilder choice(String key, String title, String subtitle, String[] labels, String[] values, String defaultValue) {
            rows.add(Row.choice(key, title, subtitle, labels, values, defaultValue));
            return this;
        }

        public PageBuilder action(String title, String subtitle, int iconResId, Action action) {
            rows.add(Row.action(title, subtitle, iconResId, action));
            return this;
        }

        public PageBuilder action(String title, String subtitle, Action action) {
            rows.add(Row.action(title, subtitle, 0, action));
            return this;
        }

        private static boolean isPlaceholderInfo(String text) {
            String lower = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
            if (lower.isEmpty()) {
                return true;
            }
            if (lower.endsWith(" information") || lower.startsWith("options for ")) {
                return true;
            }
            return lower.startsWith("th\u00f4ng tin ") && lower.length() < 60 && !lower.contains(":");
        }

        private List<Row> build() {
            return rows;
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private final List<Row> visibleRows = new ArrayList<>();
    private UniversalRecyclerView listView;
    private EmptyTextProgressView emptyView;
    private String searchQuery = "";

    @Override
    protected boolean useSimpleActionBar() {
        return true;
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

    @Override
    protected org.telegram.ui.Components.RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    /** Override to hide the shared search field on pages that do not need it. */
    protected boolean supportsSearch() {
        return rows.size() >= 8;
    }

    @Override
    public boolean onFragmentCreate() {
        rebuildRows();
        return super.onFragmentCreate();
    }

    private void rebuildRows() {
        rows.clear();
        PageBuilder builder = new PageBuilder();
        configure(builder);
        rows.addAll(builder.build());
        applyFilter();
    }

    /** Re-runs {@link #configure(PageBuilder)} so dynamic counters/rows stay current. */
    public void rebuild() {
        rebuildRows();
        refresh();
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(getPageTitle());
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        if (supportsSearch()) {
            ActionBarMenuItem searchItem = simpleActionBar.createMenu()
                    .addItem(0, R.drawable.outline_header_search)
                    .setIsSearchField(true)
                    .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                        @Override
                        public void onSearchCollapse() {
                            searchQuery = "";
                            applyFilter();
                            refresh();
                        }

                        @Override
                        public void onTextChanged(EditText editText) {
                            searchQuery = editText == null ? ""
                                    : editText.getText().toString().trim().toLowerCase(Locale.ROOT);
                            applyFilter();
                            refresh();
                        }
                    });
            searchItem.setSearchFieldHint(getString(R.string.HihigramSearchHint));
            searchItem.setContentDescription(getString(R.string.Search));
        }

        FrameLayout contentView = new FrameLayout(context);
        contentView.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, null);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        listView.adapter.setApplyBackground(false);
        FrameLayout.LayoutParams listLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        listLp.gravity = Gravity.TOP;
        contentView.addView(listView, listLp);
        emptyView = new EmptyTextProgressView(context);
        emptyView.showTextView();
        emptyView.setShowAtCenter(true);
        emptyView.setText(getString(R.string.NoResult));
        contentView.addView(emptyView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        listView.setEmptyView(emptyView);
        fragmentView = contentView;
        return fragmentView;
    }

    private void applyFilter() {
        visibleRows.clear();
        if (TextUtils.isEmpty(searchQuery)) {
            visibleRows.addAll(rows);
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (row.type == ROW_HEADER) {
                boolean anyVisible = false;
                for (int j = i + 1; j < rows.size() && rows.get(j).type != ROW_HEADER; j++) {
                    if (matchesQuery(rows.get(j))) {
                        anyVisible = true;
                        break;
                    }
                }
                if (anyVisible) {
                    visibleRows.add(row);
                }
            } else if (matchesQuery(row)) {
                visibleRows.add(row);
            }
        }
    }

    private boolean matchesQuery(Row row) {
        if (row == null || TextUtils.isEmpty(searchQuery)) {
            return true;
        }
        String title = row.title == null ? "" : row.title.toLowerCase(Locale.ROOT);
        String subtitle = row.subtitle == null ? "" : row.subtitle.toString().toLowerCase(Locale.ROOT);
        String defaultValue = row.defaultValue == null ? "" : row.defaultValue.toLowerCase(Locale.ROOT);
        return title.contains(searchQuery) || subtitle.contains(searchQuery) || defaultValue.contains(searchQuery);
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        for (int i = 0; i < visibleRows.size(); i++) {
            Row row = visibleRows.get(i);
            switch (row.type) {
                case ROW_HEADER:
                    items.add(UItem.asHeader(row.title));
                    break;
                case ROW_INFO:
                    items.add(UItem.asShadow(row.title));
                    break;
                case ROW_TOGGLE: {
                    UItem item = UItem.asCheck(i, row.title, row.subtitle);
                    item.setChecked(HihigramPrefs.getBool(row.key, Boolean.parseBoolean(row.defaultValue)));
                    items.add(item);
                    break;
                }
                case ROW_TEXT: {
                    String value = HihigramPrefs.getString(row.key, row.defaultValue);
                    CharSequence detail = TextUtils.isEmpty(value) ? row.subtitle : value;
                    if (row.iconResId != 0) {
                        items.add(UItem.asButton(i, row.iconResId, row.title, detail));
                    } else {
                        items.add(UItem.asButton(i, row.title, detail));
                    }
                    break;
                }
                case ROW_CHOICE: {
                    String value = HihigramPrefs.getString(row.key, row.defaultValue);
                    String label = value;
                    if (row.values != null && row.labels != null) {
                        for (int j = 0; j < row.values.length && j < row.labels.length; j++) {
                            if (TextUtils.equals(row.values[j], value)) {
                                label = row.labels[j];
                                break;
                            }
                        }
                    }
                    if (row.iconResId != 0) {
                        items.add(UItem.asButton(i, row.iconResId, row.title, label));
                    } else {
                        items.add(UItem.asButton(i, row.title, label));
                    }
                    break;
                }
                case ROW_ACTION:
                    if (row.iconResId != 0) {
                        items.add(UItem.asButton(i, row.iconResId, row.title, row.subtitle));
                    } else if (TextUtils.isEmpty(row.subtitle)) {
                        items.add(UItem.asButton(i, row.title));
                    } else {
                        items.add(UItem.asButton(i, row.title, row.subtitle));
                    }
                    break;
                default:
                    break;
            }
        }
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id < 0 || item.id >= visibleRows.size()) {
            return;
        }
        Row row = visibleRows.get(item.id);
        if (row.type == ROW_TOGGLE) {
            HihigramPrefs.toggleBool(row.key, Boolean.parseBoolean(row.defaultValue));
            refresh();
            onPreferenceChanged(row.key);
        } else if (row.type == ROW_TEXT) {
            editText(row);
        } else if (row.type == ROW_CHOICE) {
            choose(row);
        } else if (row.type == ROW_ACTION && row.action != null) {
            row.action.run(this);
            refresh();
        }
    }

    protected void onPreferenceChanged(String key) {
    }

    public String getString(int res) {
        return LocaleController.getString(res);
    }

    public void refresh() {
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    public void toast(int stringRes) {
        toast(getString(stringRes));
    }

    public void toast(CharSequence text) {
        if (getParentActivity() != null && !TextUtils.isEmpty(text)) {
            Toast.makeText(getParentActivity(), text, Toast.LENGTH_SHORT).show();
        }
    }

    public void showMessage(int titleRes, CharSequence message) {
        showMessage(getString(titleRes), message);
    }

    public void showMessage(CharSequence title, CharSequence message) {
        if (getParentActivity() == null) {
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(getString(R.string.OK), null);
        showDialog(builder.create());
    }

    /** Generic single-field prompt used by remark, label and QR pages. */
    public void promptText(CharSequence title, String initial, boolean multiline, TextCallback callback) {
        if (getParentActivity() == null) {
            return;
        }
        EditText input = new EditText(getParentActivity());
        input.setText(initial == null ? "" : initial);
        input.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        input.setSingleLine(!multiline);
        input.setInputType(multiline
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                : InputType.TYPE_CLASS_TEXT);
        input.setTextSize(16);
        FrameLayout container = new FrameLayout(getParentActivity());
        container.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT,
                0, 24, 8, 24, 8));
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(title)
                .setView(container)
                .setPositiveButton(getString(R.string.Done), null)
                .setNegativeButton(getString(R.string.Cancel), null);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = input.getText().toString();
            dialog.dismiss();
            if (callback != null) {
                callback.onText(value);
            }
        }));
        showDialog(dialog);
    }

    private void choose(Row row) {
        if (getParentActivity() == null || row.labels == null || row.values == null) {
            return;
        }
        String current = HihigramPrefs.getString(row.key, row.defaultValue);
        int selected = 0;
        for (int i = 0; i < row.values.length; i++) {
            if (TextUtils.equals(row.values[i], current)) {
                selected = i;
                break;
            }
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
        builder.setTitle(row.title);
        LinearLayout linearLayout = new LinearLayout(getParentActivity());
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        builder.setView(linearLayout);
        for (int i = 0; i < row.labels.length; i++) {
            final int index = i;
            RadioColorCell cell = new RadioColorCell(getParentActivity(), getResourceProvider());
            cell.setPadding(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
            cell.setTag(i);
            cell.setCheckColor(Theme.getColor(Theme.key_radioBackground, getResourceProvider()),
                    Theme.getColor(Theme.key_dialogRadioBackgroundChecked, getResourceProvider()));
            cell.setTextAndValue(row.labels[i], i == selected);
            cell.setBackground(Theme.createSelectorDrawable(Theme.getColor(Theme.key_listSelector, getResourceProvider()), 2));
            linearLayout.addView(cell);
            cell.setOnClickListener(v -> {
                int which = (Integer) v.getTag();
                builder.getDismissRunnable().run();
                if (which >= 0 && which < row.values.length) {
                    HihigramPrefs.setString(row.key, row.values[which]);
                    refresh();
                    onPreferenceChanged(row.key);
                }
            });
        }
        builder.setNegativeButton(getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    private void editText(Row row) {
        if (getParentActivity() == null) {
            return;
        }
        EditText input = new EditText(getParentActivity());
        input.setText(HihigramPrefs.getString(row.key, row.defaultValue));
        input.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        input.setHint(row.subtitle == null ? "" : row.subtitle);
        input.setSingleLine(!row.multiline);
        input.setInputType(row.numeric
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED
                : (row.multiline
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                : InputType.TYPE_CLASS_TEXT));
        input.setTextSize(16);
        FrameLayout container = new FrameLayout(getParentActivity());
        container.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT,
                0, 24, 8, 24, 8));
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(row.title)
                .setView(container)
                .setPositiveButton(getString(R.string.Done), null)
                .setNegativeButton(getString(R.string.Cancel), null);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = input.getText().toString();
            if (row.numeric) {
                try {
                    Integer.parseInt(value.trim());
                } catch (NumberFormatException e) {
                    input.setTextColor(Theme.getColor(Theme.key_text_RedRegular));
                    return;
                }
            }
            HihigramPrefs.setString(row.key, value);
            dialog.dismiss();
            refresh();
            onPreferenceChanged(row.key);
        }));
        showDialog(dialog);
    }

    @Override
    public void onResume() {
        super.onResume();
        rebuildRows();
        refresh();
    }
}
