package com.radolyn.ayugram.utils;

import java.util.HashMap;
import java.util.Map;

public class AyuGhostPreferences {
    public static final Map<Long, Integer> rules = new HashMap<>();
    public static int queryCalls;

    public static int getReadException(long id) {
        queryCalls++;
        return rules.getOrDefault(Math.abs(id), 0);
    }

    public static boolean shouldBlockWhenGlobalEnabled(int type) {
        queryCalls++;
        return type == 1;
    }
}
