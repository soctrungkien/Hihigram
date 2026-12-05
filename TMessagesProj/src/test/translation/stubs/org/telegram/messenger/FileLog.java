package org.telegram.messenger;

/** Standalone JVM seam: unexpected serialization errors must fail tests, not need Android logging. */
public final class FileLog {
    public static void e(String message) {
        throw new AssertionError(message);
    }

    public static void e(Throwable error) {
        throw new AssertionError(error);
    }
}
