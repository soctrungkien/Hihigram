# Standalone shared active-fragment gate regressions

From the repository root, with Python 3 and an existing **full JDK 17+**:

```powershell
python TMessagesProj/src/test/lifecycle/run_lifecycle_tests.py
# Optional explicit full JDK (not a JRE):
python TMessagesProj/src/test/lifecycle/run_lifecycle_tests.py --jdk-home 'C:\path\to\jdk-21'
```

The runner discovers `JDK_HOME`, `JAVA_HOME`, `javac` on `PATH`, and common existing
JDK locations (including cached `.gradle/jdks` installs). It does not invoke Gradle,
install dependencies, or download anything. Compiler/assertion failures produce a
nonzero exit status.

## Production code exercised

On every run the runner reads the working-tree
`TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java` and extracts these
complete declarations and bodies **verbatim**, retaining their visibility:

- `public static boolean isHihigramActiveFragment(BaseFragment fragment)`
- `private static boolean hihigramHasCoveringModal(BaseFragment fragment)`

It inserts those exact source slices into `LaunchActivity.java.template`, compiles
them with the test and isolated `stubs/`, then executes the checks on a plain JVM.
There is no second implementation of either method. The private helper is also
exercised directly through reflection. The runner prints SHA-256 hashes for the
production file and both extracted methods, checks the extraction is unchanged,
and fails if the production file changes during the run.

A separate source-contract check requires the working-tree
`BaseFragment.isFinishing()` declaration to remain public, guarding the previous
cross-package access regression. This is not a full production API/compiler check.

Generated Java and class files are kept outside the checkout, by default under
`%LOCALAPPDATA%\Temp\opencode` on Windows, and cleaned up after the run. Use
`--temp-root` to select another external temporary parent. No production files are
written.

## Coverage

The historical initial passing run contained **749 checks**, reported by group below.
A later source-only addition models drawer position independently of the open flag and
adds partial-motion rejection/recovery cases; it has **not been compiled or executed**.
The counts below do not validate that addition or subsequent production changes.

| Group | Checks |
| --- | ---: |
| Main/right/layers/sheet-stack ownership and precedence | 62 |
| Fragment/host/view/navigation readiness and recovery | 336 |
| Global overlays and passcodes | 196 |
| MainTabs wrapper and current-child covering modals | 83 |
| Private covering-modal helper truth table | 35 |
| Own positive dialog and state non-mutation | 37 |

Cases cover:

- Main, right, tablet layers, and the last sheet layout; stack-top replacement,
  empty/hidden layouts, fallback, and sheet popping.
- MainTabs current-child identity in main/layer/sheet layouts; both the wrapper's
  and visible child's dialog, story, attached-sheet and layout-sheet state;
  left-pane coverage of the right pane; stale/unselected children.
- App lock, waiting for passcode, passcode dialog, multiple passcode overlays,
  bottom-sheet tabs, drawer, ContentPreviewViewer, SecretMediaViewer, PhotoViewer,
  ArticleViewer, StoryRecorder and GroupCall, including closed/hidden recovery.
  The later, unexecuted source cases also reject partial drawer motion while its
  `isDrawerOpened()` flag is false.
- Null/missing host/view/layout, attached/shown/visibility state, finished,
  finishing, paused, removing, active/passive preview, transitions and swipes.
- A candidate's own showing confirmation dialog with no window focus is
  **intentionally allowed**, while another pane's covering dialog is rejected.
  Repeated gate calls do not dismiss dialogs, alter focus state, or instantiate
  absent global viewers.

## Limits: input-state stubs, not Android validation

Only the two extracted methods execute production logic. The host fields and all
other types are test doubles. In particular, `BaseFragment.hasSheets`, navigation
stacks, MainTabs selection, view visibility/attachment, dialogs and viewer
singletons are modeled inputs, not their real implementations.

This suite does **not** establish actual Android rendering/occlusion, lifecycle
propagation, dialog focus timing, tablet/window behavior, bot sends, unblock
continuations, auto-read scheduling or read receipts. It neither compiles the
complete production LaunchActivity nor substitutes for a full Android build or
on-device regression. It is a focused, repeatable JVM control-flow regression for
the shared gate and its private modal helper only.
