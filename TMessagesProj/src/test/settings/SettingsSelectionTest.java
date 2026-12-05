package settingsregression;

import java.util.Objects;

/** Standalone regression cases; all validation, parsing, binding and import bodies are production. */
public final class SettingsSelectionTest {
    private static final String KEY = "CustomEmojiSendMode";
    private static final String[] MODES = {"Off", "Sticker", "Hihigram tag"};
    private static final int[] INVALID = {-1, 3, Integer.MIN_VALUE, Integer.MAX_VALUE};
    private static int cases;
    private static int checks;

    public static void main(String[] args) {
        for (int index : INVALID) {
            run("selector rejects " + index, () -> {
                Fixture fixture = selector(1, MODES, null);
                check(!fixture.selector.isValidSelection(index), "out-of-range index is invalid");
            });
            run("invalid named import " + index, () -> rejectedImport(index, KEY));
            run("invalid binding " + index, () -> blankBinding(index, MODES));
            run("stale state opens unselected " + index, () -> {
                Fixture fixture = selector(index, MODES, null);
                fixture.selector.onClick(new View());
                equal(1, fixture.activity.choiceDialogs, "one selection dialog opens");
                equal(-1, fixture.activity.lastChoice.selectedIndex, "stale state maps to no selection");
                check(fixture.activity.lastChoice.items == MODES, "choice list is forwarded unchanged");
                equal(1, fixture.config.intReads, "opening snapshots the current value once");
                untouched(fixture);
            });
            run("invalid selection callback " + index, () -> {
                Fixture fixture = selector(1, MODES, null);
                fixture.selector.onClick(new View());
                fixture.activity.lastChoice.choose(index);
                untouched(fixture);
                equal(0, fixture.activity.group.listAdapter.notifications, "no adapter notification");
            });
        }
        for (int index = 0; index < MODES.length; index++) {
            final int mode = index;
            run("selector accepts " + mode, () -> {
                Fixture fixture = selector(1, MODES, null);
                check(fixture.selector.isValidSelection(mode), "each defined mode is valid");
            });
            run("valid named import and binding " + mode, () -> {
                Fixture fixture = selector(1, MODES, null);
                acceptedImport(fixture, KEY, Integer.toString(mode), mode);
                TextSettingsCell cell = bind(fixture);
                equal(MODES[mode], cell.value, "imported mode label is bound");
                equal(1, fixture.config.intReads, "binding snapshots the imported index once");
            });
            run("valid state opens selected " + mode, () -> {
                Fixture fixture = selector(mode, MODES, null);
                fixture.selector.onClick(new View());
                equal(mode, fixture.activity.lastChoice.selectedIndex, "valid current selection is retained");
                equal(1, fixture.config.intReads, "current index is read once");
                untouched(fixture);
            });
            run("valid callback repairs stale state " + mode, () -> {
                Fixture fixture = selector(Integer.MIN_VALUE, MODES, null);
                fixture.selector.onClick(new View());
                equal(-1, fixture.activity.lastChoice.selectedIndex, "corrupt state opens unselected");
                fixture.activity.lastChoice.choose(mode);
                equal(mode, fixture.config.value, "valid callback changes the in-memory value");
                equal(mode, NekoConfig.preferences.saved.get(KEY), "valid callback persists the mode");
                equal(1, fixture.config.saves, "one save");
                equal(1, NekoConfig.preferences.applies, "one preference apply");
                equal(1, fixture.activity.group.listAdapter.notifications, "one row notification");
                equal(fixture.position, fixture.activity.group.listAdapter.lastPosition, "correct row notified");
                equal(1, fixture.activity.parentLayout.rebuilds, "fragment views rebuilt once");
                equal(1, fixture.activity.group.callbacks, "settings callback runs once");
                equal(KEY, fixture.activity.group.callbackKey, "callback retains config key");
                equal(mode, fixture.activity.group.callbackValue, "callback retains selected mode");
                equal(0, fixture.activity.updates, "selection does not use import updateRows");
            });
        }

        run("binding uses one consistent index snapshot", () -> {
            Fixture fixture = selector(1, MODES, null);
            // A second Int() call would return MIN_VALUE and make a second array lookup unsafe.
            fixture.config.scriptedReads = new int[]{1, Integer.MIN_VALUE};
            TextSettingsCell cell = bind(fixture);
            equal("Sticker", cell.value, "the label uses the same index that was validated");
            equal(1, fixture.config.intReads, "no second config read between check and lookup");
            untouched(fixture);
        });
        run("null-list validator remains unbounded", () -> {
            Fixture fixture = selector(1, null, null);
            for (int index : new int[]{Integer.MIN_VALUE, -1, 0, 1, 2, 3, Integer.MAX_VALUE}) {
                check(fixture.selector.isValidSelection(index), "null-list custom index remains valid: " + index);
            }
            untouched(fixture);
        });
        run("null-list binding remains blank", () -> blankBinding(Integer.MIN_VALUE, null));
        run("null-list custom handler still owns its UI", () -> {
            int[] clicks = {0};
            Fixture fixture = selector(Integer.MIN_VALUE, null, () -> clicks[0]++);
            fixture.activity.context = null;
            fixture.selector.onClick(new View());
            equal(1, clicks[0], "custom handler runs even without a parent activity");
            equal(0, fixture.activity.choiceDialogs, "default list dialog is not used for custom UI");
            equal(0, fixture.config.intReads, "custom UI does not inspect the stale index");
            untouched(fixture);
        });
        for (int index : new int[]{Integer.MIN_VALUE, -1, 0, 1, 2, 3, Integer.MAX_VALUE}) {
            run("null-list custom import " + index, () -> {
                Fixture fixture = selector(1, null, () -> { });
                acceptedImport(fixture, KEY, Integer.toString(index), index);
            });
        }

        for (int value : INVALID) {
            run("nonselector integer import " + value, () -> {
                Fixture fixture = plain("OtherIntegerSetting", ConfigItem.configTypeInt, 7);
                acceptedImport(fixture, fixture.config.key, Integer.toString(value), value);
            });
        }
        for (boolean value : new boolean[]{false, true}) {
            run("nonselector boolean import " + value, () -> {
                Fixture fixture = plain("OtherBooleanSetting", ConfigItem.configTypeBool, !value);
                acceptedImport(fixture, fixture.config.key, Boolean.toString(value), value);
            });
        }
        run("nonselector string import", () -> {
            Fixture fixture = plain("OtherStringSetting", ConfigItem.configTypeString, "original");
            acceptedImport(fixture, fixture.config.key, "-1", "-1");
        });
        for (String malformed : new String[]{"not-an-integer", "2147483648"}) {
            run("malformed selector import " + malformed, () -> {
                Fixture fixture = selector(1, MODES, null);
                fixture.activity.importToRow(KEY, malformed, null);
                noImportDialog();
                untouched(fixture);
                scrolled(fixture, KEY);
            });
        }
        run("numeric row address rejects invalid mode", () -> rejectedImport(-1, "1"));
        run("numeric row address accepts valid mode", () -> {
            Fixture fixture = selector(1, MODES, null);
            acceptedImport(fixture, Integer.toString(fixture.position), "2", 2);
        });
        run("cancelled valid import remains unsaved", () -> {
            Fixture fixture = selector(1, MODES, null);
            fixture.activity.importToRow(KEY, "2", null);
            equal(1, AlertDialog.shown, "valid input presents confirmation");
            untouched(fixture);
            AlertDialog.last.cancel();
            untouched(fixture);
            scrolled(fixture, KEY);
        });
        run("empty non-null list rejects every index", () -> {
            Fixture fixture = selector(0, new String[0], null);
            for (int index : new int[]{Integer.MIN_VALUE, -1, 0, 1, Integer.MAX_VALUE}) {
                check(!fixture.selector.isValidSelection(index), "empty list rejects " + index);
            }
            equal("", bind(fixture).value, "empty list binds blank without an array lookup");
            fixture.activity.importToRow(KEY, "0", null);
            noImportDialog();
            fixture.selector.onClick(new View());
            equal(-1, fixture.activity.lastChoice.selectedIndex, "empty choice list opens unselected");
            fixture.activity.lastChoice.choose(0);
            untouched(fixture);
            scrolled(fixture, KEY);
        });
        System.out.println("PASS: " + cases + " focused JVM regression cases (" + checks + " checks).");
        System.out.println("Working-tree extraction + boundary stubs only; not Android or full-build validation.");
    }

    private static void rejectedImport(int index, String rowKey) {
        Fixture fixture = selector(1, MODES, null);
        fixture.activity.importToRow(rowKey, Integer.toString(index), null);
        noImportDialog();
        untouched(fixture);
        scrolled(fixture, rowKey);
    }

    private static void blankBinding(int index, Object list) {
        Fixture fixture = selector(index, list, null);
        TextSettingsCell cell = bind(fixture);
        equal("", cell.value, "invalid/custom state clears recycled text to a safe blank");
        equal(KEY, cell.title, "the row title is still bound");
        equal(1, cell.bindings, "one cell binding");
        equal(1, fixture.config.intReads, "binding reads the integer once");
        untouched(fixture);
        equal(0, fixture.activity.choiceDialogs, "binding opens no choice dialog");
    }

    private static TextSettingsCell bind(Fixture fixture) {
        TextSettingsCell cell = new TextSettingsCell();
        fixture.selector.onBindViewHolder(new RecyclerView.ViewHolder(cell));
        return cell;
    }

    private static void acceptedImport(Fixture fixture, String rowKey, String text, Object expected) {
        fixture.activity.importToRow(rowKey, text, null);
        equal(1, AlertDialog.builders, "one import builder");
        equal(1, AlertDialog.shown, "one confirmation shown");
        untouched(fixture);
        equal(0, fixture.activity.scrolls, "valid import waits for the user's response");
        AlertDialog.last.confirm();
        equal(expected, fixture.config.value, "confirmed import changes the actual ConfigItem");
        equal(expected, NekoConfig.preferences.saved.get(fixture.config.key), "confirmed import is persisted");
        equal(1, fixture.config.changes, "changed runs once");
        equal(1, fixture.config.saves, "saveConfig runs once");
        equal(1, NekoConfig.preferences.edits, "one preferences editor");
        equal(1, NekoConfig.preferences.applies, "one preference apply");
        equal(1, fixture.activity.updates, "one row refresh after import");
        equal(0, fixture.activity.group.callbacks, "existing import callback behavior is unchanged");
        scrolled(fixture, rowKey);
    }

    private static void noImportDialog() {
        equal(0, AlertDialog.builders, "invalid input constructs no confirmation dialog");
        equal(0, AlertDialog.shown, "invalid input shows no confirmation dialog");
        equal(null, AlertDialog.last, "there is no import callback to invoke");
    }

    private static void untouched(Fixture fixture) {
        equal(fixture.original, fixture.config.value, "existing in-memory value remains unchanged");
        equal(fixture.original, NekoConfig.preferences.saved.get(fixture.config.key), "existing persisted value remains unchanged");
        equal(0, fixture.config.changes, "changed is not called");
        equal(0, fixture.config.saves, "saveConfig is not called");
        equal(0, NekoConfig.preferences.edits, "no preferences editor is created");
        equal(0, NekoConfig.preferences.applies, "no preference write occurs");
        equal(0, fixture.activity.updates, "no import refresh occurs");
        equal(0, fixture.activity.group.callbacks, "no settings callback occurs");
        equal(0, fixture.activity.parentLayout.rebuilds, "no views are rebuilt");
    }

    private static void scrolled(Fixture fixture, String key) {
        equal(1, fixture.activity.scrolls, "import scrolls to its row once");
        equal(key, fixture.activity.lastScrollKey, "original row address is forwarded");
    }

    private static Fixture selector(int initial, Object list, Runnable customClick) {
        return new Fixture(KEY, ConfigItem.configTypeInt, initial, true, list, customClick);
    }

    private static Fixture plain(String key, int type, Object initial) {
        return new Fixture(key, type, initial, false, null, null);
    }

    private static final class Fixture {
        final BaseNekoXSettingsActivity activity = new BaseNekoXSettingsActivity();
        final AuditConfigItem config;
        final ConfigCellSelectBox selector;
        final Object original;
        final int position;

        Fixture(String key, int type, Object initial, boolean select, Object list, Runnable customClick) {
            original = initial;
            config = new AuditConfigItem(key, type, initial);
            // A preceding row makes numeric-address coverage independent of row zero.
            activity.group.appendCell(new PlainConfigCell());
            position = activity.group.rows.size();
            if (select) {
                selector = new ConfigCellSelectBox(null, config, list, customClick);
                activity.group.appendCell(selector);
            } else {
                selector = null;
                activity.group.appendCell(new PlainConfigCell());
            }
            activity.rowMap.put(key, position);
            activity.rowConfigMapReverse.put(position, config);
            // Seed an existing value without counting it as a write from the method under test.
            NekoConfig.preferences.saved.put(key, initial);
        }
    }

    /** Counters delegate to production ConfigItem; no parsing/validation/persistence logic is copied. */
    private static final class AuditConfigItem extends ConfigItem {
        int changes;
        int saves;
        int intReads;
        int[] scriptedReads;

        AuditConfigItem(String key, int type, Object initial) {
            super(key, type, initial);
        }

        @Override
        public int Int() {
            intReads++;
            return scriptedReads == null ? super.Int()
                    : scriptedReads[Math.min(intReads - 1, scriptedReads.length - 1)];
        }

        @Override
        public void changed(Object value) {
            changes++;
            super.changed(value);
        }

        @Override
        public void saveConfig() {
            saves++;
            super.saveConfig();
        }
    }

    private static void run(String name, Runnable test) {
        SettingsSelectionStubs.reset();
        try {
            test.run();
            check(FileLog.errors.isEmpty(), "production logged no swallowed errors: " + FileLog.errors);
            cases++;
        } catch (Throwable failure) {
            throw new AssertionError("Regression failed: " + name, failure);
        }
    }

    private static void equal(Object expected, Object actual, String message) {
        check(Objects.equals(expected, actual), message + " (expected=" + expected + ", actual=" + actual + ")");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
