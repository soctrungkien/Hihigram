package org.telegram.messenger;
import java.util.Locale;
public class LocaleController {
    public static String formatString(int id,Object... args) {
        return String.format(Locale.ROOT,id==R.string.NotificationMessageGroupText?"%1$s @ %2$s: %3$s":"%1$s: %2$s",args);
    }
}
