# Standalone notification helper regressions

Run from the repository root with **Python 3.9+ and a JDK 17+** (`JAVA_HOME`,
`PATH`, or `--java-home`):

```powershell
python TMessagesProj/src/test/notifications/run-notifications.py
```

With only a Java 17+ runtime, supply an existing Eclipse compiler JAR instead
(tested with ECJ 3.40.0; the runner never downloads or vendors it):

```powershell
python TMessagesProj/src/test/notifications/run-notifications.py --ecj-jar 'C:\tools\ecj-3.40.0.jar'
```

Compilation or assertion failure returns a nonzero exit status. Expected result:

```text
PASS: 343 helper behavior assertions (real helper sources; isolated Android/Telegram API doubles)
```

## Real code versus doubles

- The runner snapshots and compiles the **entire current production**
  `HihigramNotificationRules.java` and `KeywordReminders.java` from
  `src/main/java/org/telegram/messenger/hihigram/`, byte-for-byte, printing their
  SHA-256 hashes. No helper implementation is copied into this test directory.
- `NotificationBehaviorTest.java` preserves the original 343 assertions, including
  256 bounded chat-override insertion checks. Coverage includes normalization and
  size bounds, rule combinations/Inherit, security bypass, reaction hiding,
  account/owner isolation, opt-ins independent of legacy global flags, alert
  freshness/exclusions, FCM body verification, and bounded deduplication/highlights.
- `stubs/` supplies only small Android/Telegram/config API doubles: in-memory
  preferences, account identity, message models, fixed clock, text formatting,
  resource IDs and config booleans. Java normalization/collections use the host JVM.
- This directory is deliberately **outside `src/test/java` and all configured
  Gradle source sets**. Do not add these same-package doubles to app/test source
  sets. Only the standalone runner compiles them.
- Generated snapshots, argument files and classes use a fresh temporary directory
  (Windows: `%LOCALAPPDATA%/Temp/opencode/notifications-*`) removed on exit, including
  failure. The runner does not modify production, resources or parent build outputs;
  it does not use Gradle, network requests or Android SDK dependencies.

## Runtime limits

This is a deterministic, single-threaded **plain-JVM helper test**, not an Android
build or instrumentation/device test. Preference edits are immediately visible in
memory and `apply()` is a no-op: deduplication survives helper recreation in the
same JVM, but real disk/process persistence, queues and logout races are untested.
FCM formatting uses two simplified English templates, not real push parsing or
localized resources. Host-JVM Unicode behavior may differ from Android versions.

**NotificationsController, the editors and settings wiring are not compiled or
executed here.** Passing does not validate device mute/topic/mention exceptions,
permission/channel policy, passcode/spoiler rendering, mixed batches, placeholder
reconciliation, notification counts or delivery. Those require the parent app
compile and integration/device tests; no notification-posting API is supplied by
this harness.
