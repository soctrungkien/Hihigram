package org.telegram.messenger;

public class ImageLoader {
    public static final int CACHE_TYPE_ENCRYPTED = 2;
    public static final ImageLoader INSTANCE = new ImageLoader();
    public static ImageLoader getInstance() { return INSTANCE; }
    public void cancelForceLoadingForImageReceiver(Object receiver) {}
}
