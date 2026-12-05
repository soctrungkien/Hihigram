package org.telegram.tgnet;
public class ConnectionsManager {
    public static int now=100000; private static final ConnectionsManager instance=new ConnectionsManager();
    public static ConnectionsManager getInstance(int a) { return instance; }
    public int getCurrentTime() { return now; }
}
