package android.os;
public final class Debug {
    public static long nativeBytes;
    public static int pssKiB, memoryReads;
    public static boolean failNative, failPss;
    public static long getNativeHeapAllocatedSize() { if (failNative) throw new SecurityException(); return nativeBytes; }
    public static void getMemoryInfo(MemoryInfo info) { memoryReads++; if (failPss) throw new SecurityException(); }
    public static class MemoryInfo { public int getTotalPss() { return pssKiB; } }
}
