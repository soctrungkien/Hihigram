package org.telegram.messenger;
public class LocaleController {
public static String getString(int id) { return "res" + id; }
public static String formatString(int id, Object... args) { return "res" + id + java.util.Arrays.toString(args); }
public static String formatTTLString(int seconds) { return seconds + " seconds"; }
}
