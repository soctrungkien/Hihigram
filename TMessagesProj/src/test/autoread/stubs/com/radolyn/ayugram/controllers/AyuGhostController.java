package com.radolyn.ayugram.controllers;

/** Deliberately exposes no privacy setters or allow-read bypass. */
public class AyuGhostController {
    private static final AyuGhostController[] INSTANCES = {
            new AyuGhostController(), new AyuGhostController(), new AyuGhostController(), new AyuGhostController()
    };

    public boolean ghost;
    public boolean sendRead = true;
    public int queryCalls;

    public static AyuGhostController getInstance(int account) {
        return INSTANCES[account];
    }

    public boolean isGhostModeActive() {
        queryCalls++;
        return ghost;
    }

    public boolean isSendReadMessagePackets() {
        queryCalls++;
        return sendRead;
    }
}
