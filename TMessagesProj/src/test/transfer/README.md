# Standalone transfer regressions

From the repository root, with Python 3.8+ and a full JDK 17+:

```powershell
python TMessagesProj/src/test/transfer/run_transfer_tests.py
# Optional: run only the download guard tests.
python TMessagesProj/src/test/transfer/run_transfer_tests.py --suite guard
# Explicit dependencies/toolchain, when automatic local discovery is unavailable:
python TMessagesProj/src/test/transfer/run_transfer_tests.py --jdk-home 'C:\path\to\jdk-21' --junit-jar 'C:\deps\junit-4.13.2.jar' --hamcrest-jar 'C:\deps\hamcrest-core-1.3.jar'
```

The runner **never invokes Gradle, downloads dependencies, or edits production**. It reads existing
JUnit 4.13.2 and Hamcrest Core 1.3 jars from the local Gradle dependency cache, or accepts explicit
paths. It discovers a full JDK in `JDK_HOME`, `JAVA_HOME`, `PATH`, or local JDK installations (including
`.gradle/jdks`). `--gradle-cache` accepts a `modules-2/files-2.1` directory; `GRADLE_USER_HOME` is honored.
Each suite compiles into a separate temporary directory, removed even on failure. On Windows the
default parent is `%LOCALAPPDATA%/Temp/opencode`; use `--temp-root` to choose another external location.
No `.class` files are written into the checkout.

## What runs

These are the actual working-tree production classes, not maintained copies of their implementations:

| Suite | Production classes | JUnit tests |
| --- | --- | ---: |
| tracker | `DownloadProgressTracker`, `TransferFormat` | 13 |
| sampler | `AppPerformanceSampler` | 12 |
| guard | `LargeDownloadGuard`, `TransferFormat` | 73 |
| hud | `DownloadSpeedHud`, `DownloadProgressTracker`, `TransferFormat` | 20 |
| **Total** | | **118** |

All original 75 isolated tests are retained, with 43 additional guard regressions. Sources live under
`<suite>/tests/` and substitutes under `<suite>/stubs/`, deliberately outside `src/test/java` so Android
and Telegram substitutes are not mixed into the application's Gradle tests. The runner exits nonzero
on compilation errors, failed assertions, missing toolchain, or missing local dependencies.

### Regression coverage

- Tracker: cumulative-report baselines, duplicate suppression, per-account identity, restart/reset,
  real elapsed-time throughput, measurable-only ETA, bounded stale cleanup, long byte counters, and
  explicit IEC size/rate units.
- Sampler: process CPU deltas (100% means one busy core), UID RX/TX, unsupported/reset/baseline states,
  Java/native/PSS byte units, five-second PSS cadence, and resume baseline reset.
- HUD: preference/event subscriptions, one coalesced ticker only with active work, idle/disabled state,
  completion/failure/staleness, per-account transfers, pause/invisibility/detach/destroy, and malformed
  or background-thread notification handling.
- Guard: exact one-shot continuation, decline/back/outside cleanup, deduplicated taps, original
  document/parent/priority/cache arguments, complete versus truncated local files, sibling attachments
  not borrowing the parent's local path, and explicit-account file-database lookup.
- Ownership/lifecycle: actual right-pane dialog owner, null-owner precedence (top sheet stack, layer,
  visible right pane, selected MainTabs child), no fallback behind hidden covering layers, modal/sheet/
  story blocking, and rechecking the shared gate after navigation or before positive callbacks.
- Foreground/safety: resume/main-interface/screen state, app lock and waiting-for-passcode, preview/
  passive-preview/open-preview-animation state, and positive callbacks without window focus.
- Account identity: positive activated owner ID at prompt creation, original slot and user ID at
  approval, logout/relogin slot reuse, same user ID in another slot, and owner-scoped pending keys.
- Threshold picker: decimal MB values rather than indices, invalid index handling, nonpositive
  preference fallback, long multiplication, one-shot selection, null-owner resolution, account/owner/
  foreground/screen/lock/gate revalidation, detach/view-replacement cleanup, and failed-show retry.

## Boundaries

This is **isolated JVM validation**, not Android instrumentation or a full app build. Android views,
dialogs, notifications, preferences, traffic counters, and Telegram file/UI APIs are lightweight
substitutes. The Java/native memory checks execute on the JVM; device memory and kernel counter
behavior are not measured. `PerformanceMonitorActivity` and its Android HandlerThread/view lifecycle
are not exercised by these suites.

In particular, `guard/stubs/org/telegram/ui/LaunchActivity.java` models the shared structural gate's
pane precedence and has an explicit rejection switch. It proves the guard delegates to
`LaunchActivity.isHihigramActiveFragment` and re-reads it on approval; it **does not compile or execute
the full production LaunchActivity gate**. Global viewer/passcode rejection is modeled as gate
rejection. That parent-owned gate, platform dialogs, split-tablet rendering, actual passcode windows,
queued networking, and device lifecycle behavior still require integration/device validation.

No cached app build output is needed by this runner. A separate local cached-API compile used in the
initial implementation is not part of these tests; the latest attempt could not complete because
concurrent build output no longer contained required Telegram classes. Do not treat a passing JVM
suite as a successful current full-app compilation.

Last local run: **118/118 passed** with the cached Eclipse Adoptium JDK 21, targeting Java 17.
