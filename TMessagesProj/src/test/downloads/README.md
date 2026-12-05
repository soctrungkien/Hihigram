# Isolated manual-download regression tests

Run from the repository root (no Gradle):

```text
python TMessagesProj/src/test/downloads/run_download_tests.py
```

Requires Python 3.8+, a full **JDK 17+**, **JUnit 4.13.2**, and **Hamcrest Core 1.3**. Only Python's standard library is used; no tree-sitter, temporary fixture source, Git history, network access, or dependency download is required. The runner discovers an installed JDK and reads existing jars from the local Gradle cache; it never invokes Gradle. Overrides:

```text
python TMessagesProj/src/test/downloads/run_download_tests.py --jdk-home "<jdk-home>" --junit-jar "<junit-4.13.2.jar>" --hamcrest-jar "<hamcrest-core-1.3.jar>" --temp-root "<outside-checkout-directory>"
```

Expected result: **60 JUnit tests** — 30 `ManualDownloadIntegrationTest` + 30 baseline `LargeDownloadGuardTest`. Looped scenarios are not counted as separate tests. The guard snapshot deliberately duplicates the original handoff's helper checks; it does not replace or depend on the separately owned, broader `../transfer/guard/` suite. Keep the runners' classpaths separate (the helper test class has the same qualified name).

## What is compiled

- Current working-tree **production `LargeDownloadGuard.java` and `TransferFormat.java`**, directly; neither is copied or substituted.
- Unchanged method source slices extracted on every run from production `ChatMessageCell.java`: `runManualDocumentDownload`, `didPressMiniButton`, `performMiniButtonAction`, `didPressButton`, `performButtonAction`, and `getMessageObject`.
- Unchanged production `SharedDocumentCell.downloadDocument`.
- `templates/*.java.in` supply only the surrounding cell fields/test doubles; `stubs/` supplies Android/Telegram/config dependencies. Tested method implementations are not maintained in fixtures.
- Two **source-only** checks require `FilteredSearchView` and `SharedMediaLayout` unloaded/nonloading branches to call the row method with their existing owner/account, `PRIORITY_LOW`, and cache `0`.

The small comment/string-aware balanced-brace extractor fails if a requested method is missing/ambiguous; `javac --release 17` checks the resulting compilation. Generated sources/classes and Java temporary test files live outside the checkout and are removed after success or failure. No production files are written.

## Covered

- Explicit main chat document/GIF/video (including encrypted video), web document, secret round-video, standalone audio/music, and mini audio/music/video/round download actions.
- No enqueue, download-store/loading-flag/progress/icon/layout mutations before approval; duplicate approval runs once; decline/dismiss/repeated taps do not start a download.
- Image-receiver round/GIF/wallpaper actions wait for approval; direct loader actions retain document/parent identity and priority/cache arguments.
- Stale message/deferred/recycled binding, attachment, account/message identity, document replacement, action/type/transcription/media/encryption/secret state, and delegate changes reject delayed chat approval. Row approval also rejects loaded/loading/rebound states.
- Disabled-wrapper immediate behavior, complete local file and already-loading bypasses; row account 1 capture; navigation/account changes before approval.
- Playback/stream entry, transcribed-round playback, mini cancellation, automatic GIF state-2 animation, and sensitive reveal do not acquire new confirmations.
- Guard baseline: threshold/picker values, modal refusal, coalescing/one-shot behavior, owner/lifecycle rejection and cleanup, local-vs-truncated files, related-parent attach paths, explicit-account database lookup, and UI-thread rejection.

## Limitations / uncovered

This is **not an Android build, instrumentation test, whole-file Java syntax check, or proof of binary compatibility** with real cell dependencies. Views, dialogs, configuration, message APIs, FileLoader queues, image loading and playback are deterministic JVM doubles. Actual network/streaming/auto-download/queue restoration, rendering, touch/accessibility dispatch, loaded-file opening, and full observer/binding flows are not executed. Image-receiver tests count calls, not real image-download parameters/completion. In-place document ID/DC mutations are checked by production but are not separate scenarios in these original 60 tests.

`LaunchActivity.isHihigramActiveFragment` is explicitly **stubbed** with a simplified single-owner model: real tablet/sheet/layer/tab ownership, covering viewers, lock/logout/relogin/preview changes, window focus, and Android lifecycle races need the broader guard suite and device/full-build checks. No poll, EnterView, settings UI/resources, photo-size-only download, FileLoader-core, autoplay, or background call sites are extracted or tested. The baseline picker tests validate in-memory values only, not preference persistence.

The helper still validates foreground/account ownership before its disabled flag. The edited cell wrappers intentionally bypass it when disabled; both behaviors are represented here.
