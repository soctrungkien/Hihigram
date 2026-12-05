package settingsregression;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** UI/persistence boundary substitutes only; selection and import decisions come from production. */
public final class SettingsSelectionStubs {
    public static String getString(String key) {
        return key;
    }

    public static String getString(int resource) {
        return "resource-" + resource;
    }

    static void reset() {
        NekoConfig.preferences = new MemoryPreferences();
        AlertDialog.builders = 0;
        AlertDialog.shown = 0;
        AlertDialog.last = null;
        FileLog.errors.clear();
    }
}

class Context { }
class View { }

final class RecyclerView {
    static class ViewHolder {
        final View itemView;

        ViewHolder(View itemView) {
            this.itemView = itemView;
        }
    }
}

final class TextSettingsCell extends View {
    String title;
    String value = "recycled value that must be cleared";
    int bindings;

    void setTextAndValue(String title, String value, boolean animated, boolean divider, boolean rtl) {
        this.title = title;
        this.value = value;
        bindings++;
    }
}

abstract class AbstractConfigCell {
    protected CellGroup cellGroup;

    void bindCellGroup(CellGroup group) {
        cellGroup = group;
    }

    public CharSequence getTitle() {
        return null;
    }
}

interface WithBindConfig {
    ConfigItem getBindConfig();
}

interface WithKey {
    String getKey();
}

final class PlainConfigCell extends AbstractConfigCell { }

final class CellGroup {
    static final int ITEM_TYPE_TEXT_SETTINGS_CELL = 2;
    BaseFragment thisFragment;
    SelectionAdapter listAdapter = new SelectionAdapter();
    final ArrayList<AbstractConfigCell> rows = new ArrayList<>();
    int callbacks;
    String callbackKey;
    Object callbackValue;

    CellGroup(BaseFragment fragment) {
        thisFragment = fragment;
    }

    void appendCell(AbstractConfigCell cell) {
        cell.bindCellGroup(this);
        rows.add(cell);
    }

    boolean needSetDivider(AbstractConfigCell cell) {
        return rows.indexOf(cell) < rows.size() - 1;
    }

    void runCallback(String key, Object value) {
        callbacks++;
        callbackKey = key;
        callbackValue = value;
    }
}

final class SelectionAdapter {
    int notifications;
    int lastPosition = -1;

    void notifyItemChanged(int position) {
        notifications++;
        lastPosition = position;
    }
}

final class ParentLayout {
    int rebuilds;
    boolean lastAnimated;
    boolean lastForce;

    void rebuildAllFragmentViews(boolean animated, boolean force) {
        rebuilds++;
        lastAnimated = animated;
        lastForce = force;
    }
}

class BaseFragment {
    Context context = new Context();
    final ParentLayout parentLayout = new ParentLayout();

    Context getParentActivity() {
        return context;
    }

    Object getResourceProvider() {
        return null;
    }

    ParentLayout getParentLayout() {
        return parentLayout;
    }
}

class SettingsActivityStub extends BaseFragment {
    final CellGroup group = new CellGroup(this);
    int updates;
    int scrolls;
    String lastScrollKey;
    int choiceDialogs;
    ChoiceDialog lastChoice;

    protected CellGroup getCellGroup() {
        return group;
    }

    void updateRows() {
        updates++;
    }

    void scrollToRow(String key, Runnable unknown) {
        scrolls++;
        lastScrollKey = key;
    }

    void showSingleChoiceDialog(Context context, String title, String[] items, int selectedIndex,
                                Object resourcesProvider, BaseNekoXSettingsActivity.RunnableInt onSelected) {
        // The real default dialog also requires a list. Null-list rows must supply custom UI.
        Objects.requireNonNull(items, "Default choice dialog requires a non-null list");
        choiceDialogs++;
        lastChoice = new ChoiceDialog(items, selectedIndex, onSelected);
    }
}

final class ChoiceDialog {
    final String[] items;
    final int selectedIndex;
    final BaseNekoXSettingsActivity.RunnableInt onSelected;

    ChoiceDialog(String[] items, int selectedIndex, BaseNekoXSettingsActivity.RunnableInt onSelected) {
        this.items = items;
        this.selectedIndex = selectedIndex;
        this.onSelected = onSelected;
    }

    void choose(int index) {
        onSelected.run(index);
    }
}

final class AlertDialog {
    static int builders;
    static int shown;
    static Builder last;

    interface OnClickListener {
        void onClick(AlertDialog dialog, int which);
    }

    static final class Builder {
        OnClickListener positive;
        OnClickListener negative;
        boolean showing;

        Builder(Context context) {
            builders++;
            last = this;
        }

        void setTitle(String title) { }
        void setMessage(String message) { }

        void setNegativeButton(String text, OnClickListener listener) {
            negative = listener;
        }

        void setPositiveButton(String text, OnClickListener listener) {
            positive = listener;
        }

        void show() {
            shown++;
            showing = true;
        }

        void confirm() {
            if (!showing || positive == null) {
                throw new AssertionError("No import confirmation is showing");
            }
            showing = false;
            positive.onClick(new AlertDialog(), -1);
        }

        void cancel() {
            if (!showing || negative == null) {
                throw new AssertionError("No cancellable import confirmation is showing");
            }
            showing = false;
            negative.onClick(new AlertDialog(), -2);
        }
    }
}

final class R {
    static final class string {
        static final int ImportSettings = 1;
        static final int ImportSettingsAlert = 2;
        static final int Cancel = 3;
        static final int Import = 4;
    }
}

final class FileLog {
    static final ArrayList<Exception> errors = new ArrayList<>();

    static void e(Exception exception) {
        errors.add(exception);
    }
}

interface SharedPreferences {
    Editor edit();

    interface Editor {
        Editor putBoolean(String key, boolean value);
        Editor putInt(String key, int value);
        Editor putLong(String key, long value);
        Editor putFloat(String key, float value);
        Editor putString(String key, String value);
        Editor putStringSet(String key, Set<String> value);
        void apply();
    }
}

final class MemoryPreferences implements SharedPreferences {
    final Map<String, Object> saved = new HashMap<>();
    int edits;
    int applies;

    public Editor edit() {
        edits++;
        return new Editor() {
            final Map<String, Object> pending = new HashMap<>();

            private Editor put(String key, Object value) {
                pending.put(key, value);
                return this;
            }

            public Editor putBoolean(String key, boolean value) { return put(key, value); }
            public Editor putInt(String key, int value) { return put(key, value); }
            public Editor putLong(String key, long value) { return put(key, value); }
            public Editor putFloat(String key, float value) { return put(key, value); }
            public Editor putString(String key, String value) { return put(key, value); }
            public Editor putStringSet(String key, Set<String> value) { return put(key, value); }

            public void apply() {
                applies++;
                saved.putAll(pending);
            }
        };
    }
}

final class NekoConfig {
    static final Object sync = new Object();
    static MemoryPreferences preferences = new MemoryPreferences();

    static SharedPreferences getPreferences() {
        return preferences;
    }
}

final class Base64 {
    static final int DEFAULT = 0;

    static String encodeToString(byte[] bytes, int flags) {
        return java.util.Base64.getEncoder().encodeToString(bytes);
    }
}
