package tw.nekomimi.nekogram.hihigram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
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
import java.util.List;

/**
 * Small data-driven settings page used by the P0/P1 ported tools.
 * Subclasses describe rows in {@link #configure(PageBuilder)}; all values are
 * stored in {@link HihigramPrefs} under the supplied key.
 */
public abstract class HihigramSettingsPageActivity extends BaseFragment {

    public interface Action {
        void run(HihigramSettingsPageActivity activity);
    }

    protected abstract CharSequence getPageTitle();

    protected abstract void configure(PageBuilder page);

    private static final int ROW_HEADER = 0;
    private static final int ROW_INFO = 1;
    private static final int ROW_TOGGLE = 2;
    private static final int ROW_TEXT = 3;
    private static final int ROW_CHOICE = 4;
    private static final int ROW_ACTION = 5;
    private static final int ROW_CUSTOM = 6;

    protected static final class Row {
        int type;
        String key;
        String title;
        String subtitle;
        String defaultValue;
        String[] labels;
        String[] values;
        boolean numeric;
        boolean multiline;
        int iconResId;
        Action action;
        Runnable custom;
        UItem item;

        static Row header(String title) {
            Row row = new Row();
            row.type = ROW_HEADER;
            row.title = title;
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
            row.subtitle = subtitle;
            row.defaultValue = String.valueOf(defaultValue);
            return row;
        }

        static Row text(String key, String title, String subtitle, String defaultValue) {
            Row row = new Row();
            row.type = ROW_TEXT;
            row.key = key;
            row.title = title;
            row.subtitle = subtitle;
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
            row.subtitle = subtitle;
            row.labels = labels;
            row.values = values;
            row.defaultValue = defaultValue;
            return row;
        }

        static Row action(String title, String subtitle, int iconResId, Action action) {
            Row row = new Row();
            row.type = ROW_ACTION;
            row.title = title;
            row.subtitle = subtitle;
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
            if (!TextUtils.isEmpty(text)) {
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

        public PageBuilder numeric(String key, String title, String subtitle, String defaultValue) {
            rows.add(Row.numeric(key, title, subtitle, defaultValue));
            return this;
        }

        public PageBuilder multiline(String key, String title, String subtitle, String defaultValue) {
            rows.add(Row.multiline(key, title, subtitle, defaultValue));
            return this;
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
            rows.add(Row.action(title, subtitle, R.drawable.msg_settings, action));
            return this;
        }

        public PageBuilder custom(Row row) {
            rows.add(row);
            return this;
        }

        private List<Row> build() {
            return rows;
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private UniversalRecyclerView listView;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        rows.clear();
        PageBuilder builder = new PageBuilder();
        configure(builder);
        rows.addAll(builder.build());
        return super.onFragmentCreate();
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

        FrameLayout contentView = new FrameLayout(context);
        contentView.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, null);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        listView.adapter.setApplyBackground(false);
        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        fragmentView = contentView;
        return fragmentView;
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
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
                    items.add(UItem.asButton(i, R.drawable.msg_edit, row.title,
                            TextUtils.isEmpty(value) ? (row.subtitle == null ? "" : row.subtitle) : value));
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
                    items.add(UItem.asButton(i, row.iconResId != 0 ? row.iconResId : R.drawable.msg_settings,
                            row.title, label));
                    break;
                }
                case ROW_ACTION:
                    items.add(UItem.asButton(i, row.iconResId != 0 ? row.iconResId : R.drawable.msg_settings,
                            row.title, row.subtitle));
                    break;
                default:
                    break;
            }
        }
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id < 0 || item.id >= rows.size()) {
            return;
        }
        Row row = rows.get(item.id);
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
        if (!TextUtils.isEmpty(row.subtitle)) {
            builder.setMessage(row.subtitle);
        }
        builder.setItems(row.labels, (dialog, which) -> {
            if (which >= 0 && which < row.values.length) {
                HihigramPrefs.setString(row.key, row.values[which]);
                refresh();
                onPreferenceChanged(row.key);
            }
        });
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
        refresh();
    }
}
