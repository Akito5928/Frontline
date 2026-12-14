package com.frontline.game;

import com.frontline.team.Team;

/**
 * Hand-over from the title screen (client) to the integrated server: the client stores what the player
 * chose, creates/loads the FL world, and the server starts the match once the player has joined.
 * Only used in singleplayer, where client and server share one JVM. The server still validates everything.
 */
public final class PendingDeploy {
    private static boolean active;
    private static Team team = Team.ATTACKERS;
    private static String classId = "assault";
    private static String primaryId = "";
    private static int teamSize = 4;
    private static String difficulty = "easy";
    private static int faction;
    private static long startAtServerTick = -1;

    private PendingDeploy() {}

    public static synchronized void set(Team t, String cls, String primary, int size, String diff, int fac) {
        active = true;
        team = t;
        classId = cls;
        primaryId = primary;
        teamSize = size;
        difficulty = diff;
        faction = fac;
        startAtServerTick = -1;
    }

    public static synchronized boolean isActive() { return active; }
    public static synchronized Team team() { return team; }
    public static synchronized String classId() { return classId; }
    public static synchronized String primaryId() { return primaryId; }
    public static synchronized int teamSize() { return teamSize; }
    public static synchronized String difficulty() { return difficulty; }
    public static synchronized int faction() { return faction; }

    /** The server arms the start a few seconds after the player joined (the world needs a moment to settle). */
    public static synchronized void arm(long serverTick) {
        if (active && startAtServerTick < 0) {
            startAtServerTick = serverTick;
        }
    }

    public static synchronized boolean isDue(long serverTick) {
        return active && startAtServerTick >= 0 && serverTick >= startAtServerTick;
    }

    public static synchronized void clear() {
        active = false;
        startAtServerTick = -1;
    }
}
