package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import tw.nekomimi.nekogram.NekoConfig;

/** Labs: raw key-value editor for the app's own configuration flags. */
public class HihigramLabsActivity extends BaseFragment {

    private static final class Entry {
        final String file;
        final String key;
        final Object value;

        Entry(String file, String key, Object value) {
            this.file = file;
            this.key = key;
            this.value = value;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final List<Entry> shown = new ArrayList<>();
    private UniversalRecyclerView listView;
    private String query;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(getString(R.string.HihigramLabsTitle));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });
        ActionBarMenu menu = actionBar.createMenu();
        ActionBarMenuItem search = menu.addItem(0, R.drawable.outline_header_search)
                .setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchCollapse() {
                        query = null;
                        rebuild();
                    }

                    @Override
                    public void onTextChanged(EditText editText) {
                        String text = editText.getText().toString().trim().toLowerCase();
                        query = text.isEmpty() ? null : text;
                        rebuild();
                    }
                });
        search.setSearchFieldHint(getString(R.string.Search));

        loadEntries();
        rebuild();

        FrameLayout contentView = new FrameLayout(context);
        contentView.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        listView = new UniversalRecyclerView(this, this::fillItems, this::onClick, null);
        listView.setSections();
        listView.adapter.setApplyBackground(false);
        contentView.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        actionBar.setAdaptiveBackground(listView);
        fragmentView = contentView;
        return fragmentView;
    }

    private void loadEntries() {
        entries.clear();
        addPreferences("nkmrcfg", NekoConfig.getPreferences());
        if (ApplicationLoader.applicationContext != null) {
            addPreferences("exteraconfig", ApplicationLoader.applicationContext
                    .getSharedPreferences("exteraconfig", Context.MODE_PRIVATE));
        }
    }

    private void addPreferences(String file, SharedPreferences preferences) {
        if (preferences == null) {
            return;
        }
        Map<String, ?> all = new TreeMap<>(preferences.getAll());
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            entries.add(new Entry(file, entry.getKey(), entry.getValue()));
        }
    }

    private void rebuild() {
        shown.clear();
        for (Entry entry : entries) {
            if (query == null || entry.key.toLowerCase().contains(query)) {
                shown.add(entry);
            }
        }
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.HihigramLabsTitle)));
        items.add(UItem.asShadow(getString(R.string.HihigramLabsInfo)));
        if (shown.isEmpty()) {
            items.add(UItem.asShadow(getString(R.string.NoResult)));
            return;
        }
        for (int i = 0; i < shown.size(); i++) {
            Entry entry = shown.get(i);
            items.add(UItem.asButton(i, entry.key, typeName(entry.value) + ": " + String.valueOf(entry.value)));
        }
    }

    private static String typeName(Object value) {
        if (value instanceof Boolean) return "bool";
        if (value instanceof Integer) return "int";
        if (value instanceof Long) return "long";
        if (value instanceof Float) return "float";
        return "string";
    }

    private void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id < 0 || item.id >= shown.size()) {
            return;
        }
        edit(shown.get(item.id));
    }

    private void edit(Entry entry) {
        if (getParentActivity() == null) {
            return;
        }
        if (!(entry.value instanceof Boolean || entry.value instanceof Integer
                || entry.value instanceof Long || entry.value instanceof Float
                || entry.value instanceof String)) {
            BulletinFactory.of(this).createSimpleBulletin(R.raw.info,
                    getString(R.string.HihigramLabsReadOnly)).show();
            return;
        }
        EditText input = new EditText(getParentActivity());
        input.setText(String.valueOf(entry.value));
        input.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        input.setHint(entry.key);
        input.setSingleLine(true);
        input.setInputType(entry.value instanceof String
                ? InputType.TYPE_CLASS_TEXT : InputType.TYPE_CLASS_TEXT);
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider())
                .setTitle(entry.key)
                .setMessage(entry.file)
                .setView(input)
                .setPositiveButton(getString(R.string.Done), null)
                .setNegativeButton(getString(R.string.Cancel), null)
                .setNeutralButton(getString(R.string.Delete), null);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                SharedPreferences preferences = preferencesFor(entry.file);
                if (preferences != null) {
                    preferences.edit().remove(entry.key).apply();
                    dialog.dismiss();
                    loadEntries();
                    rebuild();
                    BulletinFactory.of(HihigramLabsActivity.this).createSimpleBulletin(R.raw.info,
                            getString(R.string.HihigramLabsRestart)).show();
                }
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String raw = input.getText().toString();
                if (save(entry, raw)) {
                    dialog.dismiss();
                    loadEntries();
                    rebuild();
                    BulletinFactory.of(this).createSimpleBulletin(R.raw.info,
                            getString(R.string.HihigramLabsRestart)).show();
                } else {
                    input.setTextColor(Theme.getColor(Theme.key_text_RedRegular));
                }
            });
        });
        showDialog(dialog);
    }

    private static SharedPreferences preferencesFor(String file) {
        if (ApplicationLoader.applicationContext == null) {
            return null;
        }
        return "nkmrcfg".equals(file)
                ? NekoConfig.getPreferences()
                : ApplicationLoader.applicationContext.getSharedPreferences(file, Context.MODE_PRIVATE);
    }

    private boolean save(Entry entry, String raw) {
        SharedPreferences preferences = preferencesFor(entry.file);
        if (preferences == null) {
            return false;
        }
        SharedPreferences.Editor editor = preferences.edit();
        try {
            if (entry.value instanceof Boolean) {
                String value = raw.trim().toLowerCase();
                if (!value.equals("true") && !value.equals("false")) return false;
                editor.putBoolean(entry.key, value.equals("true"));
            } else if (entry.value instanceof Integer) {
                editor.putInt(entry.key, Integer.parseInt(raw.trim()));
            } else if (entry.value instanceof Long) {
                editor.putLong(entry.key, Long.parseLong(raw.trim()));
            } else if (entry.value instanceof Float) {
                editor.putFloat(entry.key, Float.parseFloat(raw.trim()));
            } else {
                editor.putString(entry.key, raw);
            }
        } catch (NumberFormatException e) {
            return false;
        }
        return editor.commit();
    }
}
