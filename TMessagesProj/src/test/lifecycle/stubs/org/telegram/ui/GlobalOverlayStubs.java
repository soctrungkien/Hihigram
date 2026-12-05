package org.telegram.ui;

/** Plain mutable singleton state; no actual viewer/window functionality. */
final class ContentPreviewViewer {
    static ContentPreviewViewer instance;
    boolean visible;
    public static boolean hasInstance() { return instance != null; }
    public static ContentPreviewViewer getInstance() {
        if (instance == null) throw new AssertionError("ContentPreviewViewer unexpectedly created");
        return instance;
    }
    public boolean isVisible() { return visible; }
}

final class SecretMediaViewer {
    static SecretMediaViewer instance;
    boolean visible;
    public static boolean hasInstance() { return instance != null; }
    public static SecretMediaViewer getInstance() {
        if (instance == null) throw new AssertionError("SecretMediaViewer unexpectedly created");
        return instance;
    }
    public boolean isVisible() { return visible; }
}

final class PhotoViewer {
    static PhotoViewer instance;
    boolean visible;
    public static boolean hasInstance() { return instance != null; }
    public static PhotoViewer getInstance() {
        if (instance == null) throw new AssertionError("PhotoViewer unexpectedly created");
        return instance;
    }
    public boolean isVisible() { return visible; }
}

final class ArticleViewer {
    static ArticleViewer instance;
    boolean visible;
    public static boolean hasInstance() { return instance != null; }
    public static ArticleViewer getInstance() {
        if (instance == null) throw new AssertionError("ArticleViewer unexpectedly created");
        return instance;
    }
    public boolean isVisible() { return visible; }
}

final class GroupCallActivity {
    public static boolean groupCallUiVisible;
}
