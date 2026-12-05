package org.telegram.ui.ActionBar;
public class Theme {
public static final int key_windowBackgroundWhiteBlackText = 1, key_windowBackgroundWhite = 2, key_divider = 3;
public static int getColor(int key) { return key; }
public interface Colorable { void updateColors(); }
}
