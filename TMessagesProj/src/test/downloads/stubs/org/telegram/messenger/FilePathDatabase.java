package org.telegram.messenger;

public class FilePathDatabase {
    public String path;
    public boolean locallyCreated;
    public int queries;
    public String getPath(long id, int dc, int type, boolean queue) { queries++; return path; }
    public boolean isLocallyCreated(String path) { return locallyCreated; }
}
