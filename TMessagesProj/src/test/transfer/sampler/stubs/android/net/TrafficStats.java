package android.net;
public final class TrafficStats {
    public static long rx, tx;
    public static int rxUid, txUid;
    public static boolean failRx, failTx;
    public static long getUidRxBytes(int uid) { rxUid = uid; if (failRx) throw new SecurityException(); return rx; }
    public static long getUidTxBytes(int uid) { txUid = uid; if (failTx) throw new NoSuchMethodError(); return tx; }
}
