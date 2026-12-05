package org.telegram.messenger;

public class MediaController {
    public static final MediaController INSTANCE = new MediaController();
    public static MediaController getInstance() { return INSTANCE; }
    public boolean isPlayingMessage(MessageObject message) { return false; }
    public void cleanupPlayer(boolean a, boolean b) {}
    public boolean pauseMessage(MessageObject message) { return true; }
    public MessageObject getPlayingMessageObject() { return null; }
}
