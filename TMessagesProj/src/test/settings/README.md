# Standalone settings-selection regressions

Run from the repository root in Windows PowerShell with an existing full JDK 21+:

```powershell
.\TMessagesProj\src\test\settings\run-settings-selections.ps1
# To select a specific installed JDK:
.\TMessagesProj\src\test\settings\run-settings-selections.ps1 -JdkHome 'C:\path\to\jdk-21'
```

The runner uses only `javac` and its matching `java`; no Gradle, Android SDK, JUnit,
downloads, commits, or pushes. It discovers existing JDKs through `JDK_HOME`,
`JAVA_HOME`, `PATH`, or common installation/cache locations. Reading a cached
`.gradle/jdks` installation does not execute Gradle.

## Production code actually executed

`ExtractSettingsSelections.java` reads the current working-tree sources on every run:

- The **entire class body** of `ConfigCellSelectBox`, including its real constructor,
  `isValidSelection(int)`, `onBindViewHolder()`, `onClick()`, and selection callback.
- The **entire class body** of `ConfigItem`, including the real integer/string/boolean
  parser, value accessors, setters, `changed()`, and `saveConfig()`.
- `BaseNekoXSettingsActivity.importToRow()`, `RunnableInt`, and its two relevant row-map
  fields.

These blocks are copied **verbatim**, not maintained as test implementations. Only the
surrounding package/import wiring and the unrelated activity superclass are replaced to
connect simple type names to the test boundary stubs. The extractor fails if a required
production declaration is missing or ambiguous and prints each source's SHA-256. The
assertions do not call startup repair or independently reimplement selection validation.

Generated Java wrappers and `.class` files live only under
`%LOCALAPPDATA%/Temp/opencode/settings-selections-<guid>` and are removed in `finally`,
including after a failure. Production files are read, never written. The test sources live
outside `src/test/java` so their substitutes are not mixed into normal Gradle tests.

## Coverage

The current run contains **56 independently named cases / 875 checks**:

- A three-item `CustomEmojiSendMode` selector rejects `-1`, `3`, `Integer.MIN_VALUE`,
  and `Integer.MAX_VALUE` imports **before constructing or showing a dialog**. There is
  no call to `changed()` or `saveConfig()`, no preferences editor/apply, no value mutation,
  and the import falls back to scrolling to the row.
- Each corrupt current value binds a safe empty value label, clearing recycled text
  without an out-of-bounds array access. A scripted value change on a second `Int()`
  read proves binding validates and indexes one consistent snapshot.
- Modes `0..2` pass validation, require import confirmation before persistence, save
  exactly once when confirmed, and bind their corresponding labels. Cancelling a valid
  import leaves both memory and persisted values untouched.
- Opening a selector with stale state maps it to selected index `-1` without a crash
  or write. Invalid selection callbacks cause no persistence, row notification,
  fragment rebuild, or settings callback; valid callbacks repair stale state and retain
  those existing side effects.
- Numeric row addresses retain the same accept/reject behavior as named addresses.
- A null-list custom selector remains unbounded for integer imports (including both
  extremes), binds blank, and invokes its custom handler instead of the default list UI.
  **This does not assert that the default choice dialog supports a null list:** such rows
  must continue supplying their custom UI.
- Nonselector integer imports retain unrestricted integer values; boolean and string
  imports remain supported. Malformed/overflowing integer text is still rejected.
- An empty **non-null** list rejects every index and binds safely.

Counts refer to runtime case invocations (including individual boundary values), not the
number of Java methods. Each failure identifies the case name, and a failed assertion,
extraction, compilation, or Java process makes the script fail.

## Stubs and limits

`SettingsSelectionStubs.java` supplies recording substitutes for Android/Telegram UI
classes, row groups/adapters, resources/localization, preference storage, and logging.
The import confirmation stub records construction/showing and invokes the actual extracted
positive/negative callbacks only when a test confirms/cancels. The choice-dialog stub
records the selected index and exposes the actual production selection callback.
`AuditConfigItem` only counts calls (and scripts reads in the snapshot case); ordinary
reads, parsing, mutation, and saving delegate to the extracted production `ConfigItem`.
Preferences use an in-memory map rather than Android disk I/O.

This is **focused JVM extraction coverage, not Android/runtime or full-build validation**.
It does not execute URI/deep-link routing, the complete settings activity/row assembly,
`NaConfig` initialization or migration, `showSingleChoiceDialog()`'s Android layout,
RecyclerView recycling/layout/accessibility, real `SharedPreferences` persistence/threading,
Kotlin interoperability, or resource resolution. The mode key and three labels are fixture
inputs; these tests validate the generic selector/import boundary used by that row, not
that the production settings screen still declares the same key/list. `scrollToRow()` and
`updateRows()` are recording stubs, not real scrolling or adapter refreshes. No production
code changes are made by this suite.
