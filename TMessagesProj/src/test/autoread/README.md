# Standalone auto-read helper regressions

From the repository root, with Windows PowerShell and a **full JDK 17+**:

```powershell
.\TMessagesProj\src\test\autoread\run-autoread.ps1
# Optional explicit JDK (not a JRE):
.\TMessagesProj\src\test\autoread\run-autoread.ps1 -JdkHome 'C:\path\to\jdk-21'
```

The runner discovers `JDK_HOME`, `JAVA_HOME`, `javac` on `PATH`, and common JDK
locations, including existing `.gradle/jdks` installs. It never runs Gradle or
downloads anything. Compilation/assertion failures fail the script.

## What runs

- A fresh **byte-for-byte snapshot of the entire working-tree**
  `src/main/java/tw/nekomimi/nekogram/helpers/HihigramAutoRead.java` is compiled,
  including its real package, imports, private guards and preference logic. The
  runner prints its SHA-256. There is no second implementation of that helper.
- `AutoReadHelperTest.java` runs **1,168 checks**: the original 276 (with the two
  active-fragment cases adapted to the shared gate), 31 call-contract checks, and
  861 readiness/gate checks. The `stubs/` directory supplies the Android/Telegram/
  Ayu/config dependencies needed to execute the real helper.
- `ExtractChatAutoRead.java` takes exact unchanged source substrings for
  `ChatActivity.hihigramTryAutoReadOnOpen()` and `hihigramScheduleAutoReadOnOpen()`,
  plus their six state declarations, into a generated screen-double subclass.
  It prints full-file and per-method SHA-256 hashes; missing/ambiguous declarations
  fail extraction. No retry/deadline/consumption implementation is copied into tests.
- `AutoReadLifecycleTest.java` runs **94 more checks** against those production
  methods **and the actual helper**: **1,262 checks total**. Test-only accessors
  supply owner, loading and separate fragment/chat pause state. A monotonic virtual
  `SystemClock` and deterministic `AndroidUtilities` queue replace real time/Handler
  dispatch. Zero-delay work is posted, not inline. The runner checks both production
  source hashes again at completion to detect concurrent edits.
- All generated source and classes live in a unique
  `%LOCALAPPDATA%/Temp/opencode/autoread-<guid>` directory, removed in `finally`.
  No production/resource files, parent build outputs, or repository files are changed.
  This directory is intentionally **outside `src/test/java`**; these substitutes
  must not enter the Android/Gradle source sets.

## Coverage

- Inherit/never/read-all truth table; opt-in with default off; account and owner
  namespaces, account-slot reuse, signed dialog IDs, guarded writes/reset, corrupt
  explicit rules failing closed, and removal/reset keeping the shared default.
- Ghost mode, disabled read packets and per-chat Ayu blocks take priority; a force
  allow cannot bypass global privacy gates. Skips preserve local unread count and mark.
- Foreground/account/owner/UI-thread gates, attachment/focus, lifecycle flags,
  transitions, preview/scheduled/special modes, topics/forums/communities/secret
  dialogs, missing/unavailable peers and actual positive bounded top-message IDs.
- `isReadyOnOpen()` leaves all cached dialog fields, unread state, preferences,
  default/privacy settings and account identity untouched, with zero read calls.
  It does not consult policy/privacy authorization. Missing/wrong cached `TL_dialog`,
  mismatching/null peers, negative/sentinel top IDs, and zero top with unread state
  are not ready. Empty zero-top chats without unread state **are** ready, allowing
  the caller to consume the attempt before later arrivals.
- The helper uses `LaunchActivity.isHihigramActiveFragment(BaseFragment)`, with
  shared active ownership supplied independently of the legacy primary-pane top:
  an active right-pane chat works even when the legacy top differs or is null;
  matching the legacy top cannot authorize an inactive pane. `markOnOpen()` rechecks
  readiness after focus, owner, cache or pane ownership changes.
- One eligible explicit call hands off exactly one bounded read, never sweeping
  unopened dialogs or other accounts. A second explicit call **can** read new unread
  state: the helper has no once-per-open deduplication. Clearing a blocking flag or
  changing unread state alone does not read. The helper itself schedules nothing;
  the extracted lifecycle methods use only the deterministic virtual UI queue.
  No send/bypass API, real wait, timer, sleeping thread or wall-clock polling is used.
- Saving, removing, resetting and looking up rules never calls a read API, even
  with a fully eligible open chat and unread dialogs in multiple accounts. Policy-
  or privacy-disabled chats are ready but `markOnOpen()` skips them; changing those
  settings afterward, or querying readiness again, does not schedule another read.
- Extracted lifecycle methods anchor the 2,500 ms deadline at first fully visible/
  resumed scheduling **even with stalled `firstLoading`**, without posting while
  loading. A load after 2,500 ms consumes without reading; 2,499 ms can read, whereas
  the exact deadline expires. Focus/cache readiness retries every 100 ms only within
  the original window. Repeated resume/loaded scheduling replaces queued work without
  resetting the deadline. Hidden, fragment-paused, chat-paused and finished checks
  neither start scheduling nor requeue existing work. Resuming after a long pause
  cannot renew the window.
- Empty, default-off, never-rule and privacy-disabled ready chats consume once,
  before later settings edits/arrivals/resume. A reentrant read-spy callback verifies
  consumption happens **before** the actual read API; only one read can occur.

## Limitations

This is a deterministic **plain-JVM helper test**, not an Android build or device
or instrumentation test. Double state replaces Android views/Looper/preferences,
Telegram peer caches/models and Ayu/config lookups. Preference `apply()` and the
read spy's local unread mutation are synchronous in memory; real disk persistence,
storage/stage queues, network receipts/interceptors and race timing are not modeled.
Missing double APIs fail compilation, but this is not a Java sandbox or a general
proof that no asynchronous behavior could ever be added.

**Only the two named `ChatActivity` methods and six state declarations are extracted.**
The full activity and its onResume/messages-loaded/visibility/pause/destroy bodies
are not executed: tests invoke the extracted scheduler as those callers would and
check a pending callback stops when hidden/paused, but do not validate lifecycle
callback wiring or cancellation hooks. Owner capture, actual Android timing,
thread/Handler behavior and normal visible-message reading still need integration/
device tests. No lifecycle retry or once-per-open algorithm is reimplemented here.

`LaunchActivity` and the settings screen remain doubles. The gate double models
structural rejection flags and supplies active-pane ownership; actual tablet/layer/
MainTabs selection and visible-child modal handling are not extracted or tested.
Stale picker/editor callbacks and server-side read delivery are also outside scope.
