package android.os;
public final class Process {
    public static long cpu;
    public static boolean fail;
    public static long getElapsedCpuTime() { if (fail) throw new SecurityException(); return cpu; }
    public static int myUid() { return 10987; }
}
