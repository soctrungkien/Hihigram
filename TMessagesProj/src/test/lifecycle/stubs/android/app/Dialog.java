package android.app;

public class Dialog {
    public boolean showing;

    public Dialog(boolean showing) {
        this.showing = showing;
    }

    public boolean isShowing() {
        return showing;
    }
}
