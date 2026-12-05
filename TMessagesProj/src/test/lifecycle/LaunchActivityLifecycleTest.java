package org.telegram.ui;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;

import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.ActionBarLayout;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheetTabsOverlay;
import org.telegram.ui.ActionBar.DrawerLayoutContainer;
import org.telegram.ui.Components.PasscodeView;
import org.telegram.ui.Components.PasscodeViewDialog;
import org.telegram.ui.Stories.recorder.StoryRecorder;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** Executes the two extracted production methods. Fixtures supply state, never a gate algorithm. */
public final class LaunchActivityLifecycleTest {
    private enum Location { MAIN, RIGHT, LAYERS, SHEET, MAIN_TABS_CHILD, LAYER_TABS_CHILD, SHEET_TABS_CHILD }
    private enum Modal { DIALOG, STORY, SHEET, LAYOUT_SHEET }

    private static int checks;
    private static final Map<String, Integer> totals = new LinkedHashMap<>();
    private static final Method COVERING;

    static {
        try {
            COVERING = LaunchActivity.class.getDeclaredMethod("hihigramHasCoveringModal", BaseFragment.class);
            COVERING.setAccessible(true);
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void active(BaseFragment fragment, boolean expected, String message) {
        boolean actual = LaunchActivity.isHihigramActiveFragment(fragment);
        check(actual == expected, message + ": expected active=" + expected + ", actual=" + actual);
    }

    private static boolean covering(BaseFragment fragment) {
        try {
            return (Boolean) COVERING.invoke(null, fragment);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not invoke extracted private helper", error);
        }
    }

    private static void group(String name, Runnable tests) {
        int before = checks;
        tests.run();
        totals.put(name, checks - before);
    }

    private static void resetGlobals() {
        SharedConfig.appLocked = false;
        SharedConfig.isWaitingForPasscodeEnter = false;
        ContentPreviewViewer.instance = null;
        SecretMediaViewer.instance = null;
        PhotoViewer.instance = null;
        ArticleViewer.instance = null;
        StoryRecorder.visible = false;
        GroupCallActivity.groupCallUiVisible = false;
    }

    private static final class Fixture {
        final LaunchActivity activity = new LaunchActivity();
        final ActionBarLayout main = new ActionBarLayout();
        final ActionBarLayout right = new ActionBarLayout();
        final ActionBarLayout layers = new ActionBarLayout();
        final ActionBarLayout lowerSheet = new ActionBarLayout();
        final ActionBarLayout sheet = new ActionBarLayout();
        final BaseFragment target;
        final ActionBarLayout ownLayout;
        BaseFragment primary;
        MainTabsActivity tabs;

        Fixture(Location location) {
            resetGlobals();
            activity.actionBarLayout = main;
            activity.rightActionBarLayout = right;
            activity.layersActionBarLayout = layers;
            primary = push(new BaseFragment(), main);
            switch (location) {
                case MAIN:
                case MAIN_TABS_CHILD:
                    ownLayout = main;
                    break;
                case RIGHT:
                    ownLayout = right;
                    break;
                case LAYERS:
                case LAYER_TABS_CHILD:
                    push(new BaseFragment(), right);
                    ownLayout = layers;
                    break;
                case SHEET:
                case SHEET_TABS_CHILD:
                    push(new BaseFragment(), right);
                    push(new BaseFragment(), layers);
                    push(new BaseFragment(), lowerSheet);
                    activity.sheetFragmentsStack.add(lowerSheet);
                    activity.sheetFragmentsStack.add(sheet);
                    ownLayout = sheet;
                    break;
                default:
                    throw new AssertionError(location);
            }
            if (location.name().endsWith("TABS_CHILD")) {
                ownLayout.stack.clear();
                tabs = push(new MainTabsActivity(), ownLayout);
                target = attach(new BaseFragment(), ownLayout);
                tabs.currentChild = target;
                if (ownLayout == main) primary = tabs;
            } else if (ownLayout == main) {
                target = primary;
            } else {
                target = push(new BaseFragment(), ownLayout);
            }
        }

        <T extends BaseFragment> T attach(T fragment, ActionBarLayout layout) {
            fragment.activity = activity;
            fragment.parent = layout;
            return fragment;
        }

        <T extends BaseFragment> T push(T fragment, ActionBarLayout layout) {
            attach(fragment, layout);
            layout.stack.add(fragment);
            return fragment;
        }

        MainTabsActivity installLeftTabs() {
            main.stack.clear();
            MainTabsActivity wrapper = push(new MainTabsActivity(), main);
            wrapper.currentChild = attach(new BaseFragment(), main);
            primary = wrapper;
            return wrapper;
        }
    }

    private static void ownership() {
        active(null, false, "null candidate");
        for (Location location : Location.values()) {
            Fixture f = new Fixture(location);
            active(f.target, true, location + " baseline");
            BaseFragment outsider = f.attach(new BaseFragment(), f.ownLayout);
            active(outsider, false, location + " same-layout nonmember is not active");
            BaseFragment cover = f.push(new BaseFragment(), f.ownLayout);
            active(f.target, false, location + " covered by a later stack entry");
            active(cover, true, location + " new top owns the pane");
            f.ownLayout.stack.remove(cover);
            active(f.target, true, location + " restored stack ownership");
        }

        Fixture f = new Fixture(Location.MAIN);
        f.activity.rightActionBarLayout = null;
        f.activity.layersActionBarLayout = null;
        active(f.target, true, "phone-like null optional panes");
        f.activity.actionBarLayout = null;
        active(f.target, false, "no active layout");

        f = new Fixture(Location.RIGHT);
        active(f.primary, false, "populated shown right pane wins over main");
        f.right.view.shown = false;
        active(f.target, false, "hidden right pane cannot own candidate");
        active(f.primary, true, "hidden right pane falls back to main");
        f.right.view.shown = true;
        f.right.stack.clear();
        active(f.primary, true, "empty right pane falls back to main");
        active(f.target, false, "empty right pane cannot authorize stale target");
        f.right.stack.add(f.target);
        f.right.view.visibility = View.GONE;
        active(f.primary, true, "GONE right pane falls back to main");
        f.right.view.visibility = View.VISIBLE;
        active(f.target, true, "shown populated right restored");

        f = new Fixture(Location.LAYERS);
        BaseFragment right = f.right.getLastFragment();
        active(right, false, "tablet layer covers right pane");
        active(f.primary, false, "tablet layer covers main pane");
        f.layers.view.shown = false;
        active(right, false, "nonempty hidden layer fails closed instead of falling through");
        f.layers.view.shown = true;
        f.layers.stack.clear();
        active(right, true, "empty layer yields to right pane");
        f.right.stack.clear();
        active(f.primary, true, "empty layer and right yield to main pane");

        f = new Fixture(Location.SHEET);
        BaseFragment lower = f.lowerSheet.getLastFragment();
        BaseFragment layer = f.layers.getLastFragment();
        active(f.primary, false, "top sheet covers main");
        active(f.right.getLastFragment(), false, "top sheet covers right");
        active(layer, false, "top sheet covers tablet layer");
        active(lower, false, "only last sheet stack owns focus structurally");
        f.sheet.view.shown = false;
        active(lower, false, "hidden last sheet does not expose older sheet");
        active(layer, false, "hidden last sheet does not expose layers");
        f.sheet.view.shown = true;
        f.sheet.stack.clear();
        active(lower, false, "empty last sheet fails closed");
        f.sheet.stack.add(f.target);
        f.activity.sheetFragmentsStack.remove(f.sheet);
        active(lower, true, "popping top sheet exposes preceding sheet");
        active(f.target, false, "popped sheet target is no longer active");
        f.activity.sheetFragmentsStack.clear();
        active(layer, true, "closing all sheet layouts exposes tablet layer");

        Fixture first = new Fixture(Location.MAIN);
        Fixture second = new Fixture(Location.MAIN);
        active(first.target, true, "uses candidate host rather than an unrelated global activity");
        active(second.target, true, "second independent host owns its own fragment");
    }

    private static void readiness() {
        Map<String, BiConsumer<Fixture, Boolean>> blocks = new LinkedHashMap<>();
        blocks.put("finished", (f, b) -> f.target.isFinished = b);
        blocks.put("finishing", (f, b) -> f.target.finishing = b);
        blocks.put("paused", (f, b) -> f.target.paused = b);
        blocks.put("removing", (f, b) -> f.target.removing = b);
        blocks.put("preview", (f, b) -> f.target.preview = b);
        blocks.put("passive preview", (f, b) -> f.target.passivePreview = b);
        blocks.put("missing host", (f, b) -> f.target.activity = b ? null : f.activity);
        blocks.put("non-LaunchActivity host", (f, b) -> f.target.activity = b ? new Activity() : f.activity);
        blocks.put("host finishing", (f, b) -> f.activity.finishing = b);
        blocks.put("host destroyed", (f, b) -> f.activity.destroyed = b);
        blocks.put("missing fragment view", (f, b) -> f.target.view = b ? null : new View());
        blocks.put("detached view", (f, b) -> f.target.view.attached = !b);
        blocks.put("not shown", (f, b) -> f.target.view.shown = !b);
        blocks.put("INVISIBLE view", (f, b) -> f.target.view.visibility = b ? View.INVISIBLE : View.VISIBLE);
        blocks.put("GONE view", (f, b) -> f.target.view.visibility = b ? View.GONE : View.VISIBLE);
        blocks.put("missing parent", (f, b) -> f.target.parent = b ? null : f.ownLayout);
        blocks.put("layout preview", (f, b) -> f.ownLayout.preview = b);
        blocks.put("layout transition", (f, b) -> f.ownLayout.transition = b);
        blocks.put("layout swipe", (f, b) -> f.ownLayout.swipe = b);
        blocks.put("layout not shown", (f, b) -> f.ownLayout.view.shown = !b);
        blocks.put("layout INVISIBLE", (f, b) -> f.ownLayout.view.visibility = b ? View.INVISIBLE : View.VISIBLE);
        blocks.put("own attached sheet", (f, b) -> f.target.sheetShown = b);
        blocks.put("own story", (f, b) -> f.target.storyShown = b);
        blocks.put("layout-hosted sheet", (f, b) -> f.ownLayout.hostedSheetShown = b);
        for (Location location : Location.values()) {
            for (Map.Entry<String, BiConsumer<Fixture, Boolean>> entry : blocks.entrySet()) {
                Fixture f = new Fixture(location);
                entry.getValue().accept(f, true);
                active(f.target, false, location + " rejects " + entry.getKey());
                entry.getValue().accept(f, false);
                active(f.target, true, location + " recovers after " + entry.getKey());
            }
        }
    }

    private static void globalOverlays() {
        Map<String, BiConsumer<Fixture, Boolean>> blocks = new LinkedHashMap<>();
        blocks.put("appLocked", (f, b) -> SharedConfig.appLocked = b);
        blocks.put("waiting for passcode", (f, b) -> SharedConfig.isWaitingForPasscodeEnter = b);
        blocks.put("passcode dialog", (f, b) -> {
            if (f.activity.passcodeDialog == null) f.activity.passcodeDialog = new PasscodeViewDialog();
            f.activity.passcodeDialog.passcodeView.visibility = b ? View.VISIBLE : View.GONE;
        });
        blocks.put("overlay passcode", (f, b) -> {
            if (f.activity.overlayPasscodeViews.isEmpty()) f.activity.overlayPasscodeViews.add(new PasscodeView());
            f.activity.overlayPasscodeViews.get(0).visibility = b ? View.VISIBLE : View.INVISIBLE;
        });
        blocks.put("bottom sheet tabs", (f, b) -> {
            if (f.activity.bottomSheetTabsOverlay == null) f.activity.bottomSheetTabsOverlay = new BottomSheetTabsOverlay();
            f.activity.bottomSheetTabsOverlay.isOpen = b;
        });
        blocks.put("drawer", (f, b) -> {
            if (f.activity.drawerLayoutContainer == null) f.activity.drawerLayoutContainer = new DrawerLayoutContainer();
            f.activity.drawerLayoutContainer.open = b;
        });
        blocks.put("partially moving drawer", (f, b) -> {
            if (f.activity.drawerLayoutContainer == null) f.activity.drawerLayoutContainer = new DrawerLayoutContainer();
            f.activity.drawerLayoutContainer.open = false;
            f.activity.drawerLayoutContainer.position = b ? 0.5f : 0f;
        });
        blocks.put("content preview", (f, b) -> {
            if (ContentPreviewViewer.instance == null) ContentPreviewViewer.instance = new ContentPreviewViewer();
            ContentPreviewViewer.instance.visible = b;
        });
        blocks.put("secret media", (f, b) -> {
            if (SecretMediaViewer.instance == null) SecretMediaViewer.instance = new SecretMediaViewer();
            SecretMediaViewer.instance.visible = b;
        });
        blocks.put("photo viewer", (f, b) -> {
            if (PhotoViewer.instance == null) PhotoViewer.instance = new PhotoViewer();
            PhotoViewer.instance.visible = b;
        });
        blocks.put("article viewer", (f, b) -> {
            if (ArticleViewer.instance == null) ArticleViewer.instance = new ArticleViewer();
            ArticleViewer.instance.visible = b;
        });
        blocks.put("story recorder", (f, b) -> StoryRecorder.visible = b);
        blocks.put("group call", (f, b) -> GroupCallActivity.groupCallUiVisible = b);
        for (Location location : Location.values()) {
            Fixture baseline = new Fixture(location);
            active(baseline.target, true, location + " absent optional overlays");
            for (Map.Entry<String, BiConsumer<Fixture, Boolean>> entry : blocks.entrySet()) {
                Fixture f = new Fixture(location);
                entry.getValue().accept(f, true);
                active(f.target, false, location + " rejects global " + entry.getKey());
                entry.getValue().accept(f, false);
                active(f.target, true, location + " hidden/closed " + entry.getKey() + " is harmless");
            }
            Fixture f = new Fixture(location);
            PasscodeView first = new PasscodeView();
            PasscodeView second = new PasscodeView();
            first.visibility = View.GONE;
            second.visibility = View.VISIBLE;
            f.activity.overlayPasscodeViews.add(first);
            f.activity.overlayPasscodeViews.add(second);
            active(f.target, false, location + " any visible passcode, not just first");
            first.visibility = View.VISIBLE;
            second.visibility = View.INVISIBLE;
            active(f.target, false, location + " visible first passcode also blocks");
            first.visibility = View.GONE;
            active(f.target, true, location + " all passcode overlays hidden");
        }
    }

    private static void setModal(BaseFragment fragment, Modal modal, boolean showing) {
        switch (modal) {
            case DIALOG: fragment.dialog = new Dialog(showing); break;
            case STORY: fragment.storyShown = showing; break;
            case SHEET: fragment.sheetShown = showing; break;
            case LAYOUT_SHEET: ((ActionBarLayout) fragment.parent).hostedSheetShown = showing; break;
            default: throw new AssertionError(modal);
        }
    }

    private static void mainTabsAndCoveringModals() {
        for (Modal modal : Modal.values()) {
            Fixture plain = new Fixture(Location.RIGHT);
            setModal(plain.primary, modal, true);
            active(plain.target, false, "plain left primary " + modal + " covers right");
            setModal(plain.primary, modal, false);
            active(plain.target, true, "plain left primary " + modal + " cleared");
            for (boolean useChild : new boolean[]{false, true}) {
                Fixture f = new Fixture(Location.RIGHT);
                MainTabsActivity wrapper = f.installLeftTabs();
                BaseFragment owner = useChild ? wrapper.currentChild : wrapper;
                setModal(owner, modal, true);
                active(f.target, false, "left MainTabs " + (useChild ? "child " : "wrapper ") + modal);
                setModal(owner, modal, false);
                active(f.target, true, "left MainTabs modal cleared " + useChild + " " + modal);
            }
        }
        Fixture right = new Fixture(Location.RIGHT);
        MainTabsActivity left = right.installLeftTabs();
        BaseFragment hiddenChild = right.attach(new BaseFragment(), right.main);
        hiddenChild.sheetShown = true;
        hiddenChild.storyShown = true;
        hiddenChild.dialog = new Dialog(true);
        active(right.target, true, "unselected child modals do not cover right pane");
        left.currentChild = hiddenChild;
        active(right.target, false, "selecting modal-owning child covers right pane");
        left.currentChild = null;
        active(right.target, true, "missing left current child is not itself a modal");
        right.main.stack.clear();
        active(right.target, true, "no primary fragment still permits populated right pane");
        right.activity.actionBarLayout = null;
        active(right.target, true, "null primary layout still permits populated right pane");

        for (Location location : new Location[]{Location.MAIN_TABS_CHILD, Location.LAYER_TABS_CHILD, Location.SHEET_TABS_CHILD}) {
            for (Modal modal : Modal.values()) {
                Fixture f = new Fixture(location);
                setModal(f.tabs, modal, true);
                active(f.target, false, location + " own wrapper " + modal + " covers child");
                setModal(f.tabs, modal, false);
                active(f.target, true, location + " own wrapper " + modal + " cleared");
            }
            Map<String, BiConsumer<MainTabsActivity, Boolean>> wrapperBlocks = new LinkedHashMap<>();
            wrapperBlocks.put("finished", (tabs, b) -> tabs.isFinished = b);
            wrapperBlocks.put("finishing", (tabs, b) -> tabs.finishing = b);
            wrapperBlocks.put("paused", (tabs, b) -> tabs.paused = b);
            for (Map.Entry<String, BiConsumer<MainTabsActivity, Boolean>> entry : wrapperBlocks.entrySet()) {
                Fixture f = new Fixture(location);
                entry.getValue().accept(f.tabs, true);
                active(f.target, false, location + " wrapper " + entry.getKey());
                entry.getValue().accept(f.tabs, false);
                active(f.target, true, location + " wrapper recovered " + entry.getKey());
            }
            Fixture f = new Fixture(location);
            BaseFragment other = f.attach(new BaseFragment(), f.ownLayout);
            f.tabs.currentChild = other;
            active(f.target, false, location + " stale child rejected");
            active(other, true, location + " current child accepted");
            f.tabs.currentChild = null;
            active(f.target, false, location + " no current child fails closed");
            f.tabs.currentChild = f.target;
            active(f.target, true, location + " current child restored");
        }
    }

    private static void modalHelperTruthTable() {
        check(!covering(null), "helper handles null fragment");
        for (int mask = 0; mask < 16; mask++) {
            Fixture f = new Fixture(Location.MAIN);
            f.target.dialog = new Dialog((mask & 1) != 0);
            f.target.storyShown = (mask & 2) != 0;
            f.target.sheetShown = (mask & 4) != 0;
            f.main.hostedSheetShown = (mask & 8) != 0;
            check(covering(f.target) == (mask != 0), "helper modal OR truth table " + mask);
            check(covering(f.target) == (mask != 0), "helper repeated call is stable " + mask);
        }
        Fixture f = new Fixture(Location.MAIN);
        f.target.dialog = new Dialog(false);
        check(!covering(f.target), "hidden dialog is not covering");
        f.target.dialog = null;
        check(!covering(f.target), "absent dialog is not covering");
    }

    private static void ownConfirmationDialogAllowed() {
        for (Location location : Location.values()) {
            Fixture f = new Fixture(location);
            f.target.dialog = new Dialog(true);
            f.target.view.windowFocus = false;
            active(f.target, true, location + " own positive confirmation dialog intentionally allowed");
            check(covering(f.target), location + " helper still recognizes that dialog when it covers another pane");
            active(f.target, true, location + " repeated own-dialog validation does not consume/mutate state");
            check(f.target.dialog.isShowing() && !f.target.view.windowFocus,
                    location + " gate leaves dialog/focus state unchanged");
            f.target.dialog.showing = false;
            active(f.target, true, location + " own hidden dialog allowed");
        }
        Fixture f = new Fixture(Location.MAIN);
        active(f.target, true, "absent viewers require no singleton creation");
        check(ContentPreviewViewer.instance == null && SecretMediaViewer.instance == null
                && PhotoViewer.instance == null && ArticleViewer.instance == null,
                "gate does not instantiate missing global viewers");
    }

    public static void main(String[] args) {
        group("pane / layers / sheet-stack ownership", LaunchActivityLifecycleTest::ownership);
        group("fragment / host / view / navigation readiness", LaunchActivityLifecycleTest::readiness);
        group("global overlays and passcodes", LaunchActivityLifecycleTest::globalOverlays);
        group("MainTabs wrapper + current-child covering modals", LaunchActivityLifecycleTest::mainTabsAndCoveringModals);
        group("private covering-modal helper", LaunchActivityLifecycleTest::modalHelperTruthTable);
        group("own positive dialog / no side effects", LaunchActivityLifecycleTest::ownConfirmationDialogAllowed);
        for (Map.Entry<String, Integer> entry : totals.entrySet()) {
            System.out.println("  " + entry.getValue() + " checks: " + entry.getKey());
        }
        System.out.println("PASS: " + checks + " JVM checks against both verbatim production methods.");
        System.out.println("Stubs model input state only; no Android lifecycle, focus timing, sends or reads are exercised.");
    }
}
