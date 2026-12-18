package com.frontline.game;

/**
 * Hand-over from the title screen (client) to the integrated server: the client stores what the player chose,
 * creates/loads the FL world, and the server starts the match once the player has joined. Only used in
 * singleplayer, where client and server share one JVM. The server still validates everything.
 */
public final class PendingDeploy {
    private static StartParams params;
    private static long startAtServerTick = -1;

    private PendingDeploy() {}

    public static synchronized void set(StartParams p) {
        params = p;
        startAtServerTick = -1;
    }

    public static synchronized boolean isActive() {
        return params != null;
    }

    public static synchronized StartParams params() {
        return params;
    }

    /** The server arms the start a few seconds after the player joined (the world needs a moment to settle). */
    public static synchronized void arm(long serverTick) {
        if (params != null && startAtServerTick < 0) {
            startAtServerTick = serverTick;
        }
    }

    public static synchronized boolean isDue(long serverTick) {
        return params != null && startAtServerTick >= 0 && serverTick >= startAtServerTick;
    }

    public static synchronized void clear() {
        params = null;
        startAtServerTick = -1;
    }
}
