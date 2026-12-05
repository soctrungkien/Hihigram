package org.telegram.messenger;

import java.io.File;
import org.telegram.tgnet.TLRPC;

// Records exact loader arguments; no queue, network, file IO or downloader implementation.
public class FileLoader {
    public static final int PRIORITY_LOW = 1, PRIORITY_NORMAL = 2, PRIORITY_NORMAL_UP = 3;
    public static final int MEDIA_DIR_CACHE = 0, MEDIA_DIR_AUDIO = 1, MEDIA_DIR_VIDEO = 2, MEDIA_DIR_DOCUMENT = 3;
    public static FileLoader[] instances = {new FileLoader(), new FileLoader()};
    public boolean loading;
    public int loads, priority, cache;
    public Object parent;
    public TLRPC.Document document;
    public final FilePathDatabase database = new FilePathDatabase();

    public static FileLoader getInstance(int account) { return instances[account]; }
    public static String getAttachFileName(TLRPC.Document document) { return document.dc_id + "_" + document.id; }
    public static File getDirectory(int type) { return null; }
    public void cancelLoadFile(TLRPC.Document document) { loading = false; }
    public boolean isLoadingFile(String file) { return loading; }
    public FilePathDatabase getFileDatabase() { return database; }
    public void loadFile(TLRPC.Document document, Object parent, int priority, int cache) {
        loads++;
        loading = true;
        this.document = document;
        this.parent = parent;
        this.priority = priority;
        this.cache = cache;
    }
}
