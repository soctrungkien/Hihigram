package app.exteraless.plugins;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;

import org.telegram.messenger.FileLog;

/**
 * Keeps a Python thread state attached to long-lived Java threads.
 *
 * <p>Chaquopy releases the thread state after every call, which is wasteful for
 * threads that call into Python constantly. The first call asks the Python side
 * to pin the current thread ({@code extera_utils.thread_state.pin()}); if that
 * module is missing or PyGILState_Ensure is unreachable, this class disables
 * itself and threads simply keep getting a state per call.
 */
public final class PythonThreadState {

    private static final int PIN_AFTER_CALLS = 16;
    private static final ThreadLocal<int[]> CALLS = new ThreadLocal<>();
    private static volatile boolean unavailable;

    private PythonThreadState() {
    }

    /** Pins the current thread immediately (use when a thread starts calling Python). */
    public static void pinCurrentThread() {
        if (unavailable || !Python.isStarted()) {
            return;
        }
        final int[] calls = calls();
        if (calls[0] < 0) {
            return;
        }
        calls[0] = -1;
        pin();
    }

    /** Counts a Python call and pins the thread after a few of them. */
    public static void onCall() {
        if (unavailable) {
            return;
        }
        final int[] calls = calls();
        if (calls[0] < 0 || ++calls[0] < PIN_AFTER_CALLS) {
            return;
        }
        calls[0] = -1;
        pin();
    }

    private static int[] calls() {
        int[] calls = CALLS.get();
        if (calls == null) {
            calls = new int[1];
            CALLS.set(calls);
        }
        return calls;
    }

    private static void pin() {
        try {
            final PyObject pinned = Python.getInstance().getModule("extera_utils.thread_state").callAttr("pin");
            if (pinned == null || !pinned.toBoolean()) {
                unavailable = true;
                FileLog.d("PythonThreadState: PyGILState_Ensure is not reachable, thread states stay per call");
            }
        } catch (Throwable t) {
            unavailable = true;
            FileLog.e("PythonThreadState: pin failed", t);
        }
    }
}
