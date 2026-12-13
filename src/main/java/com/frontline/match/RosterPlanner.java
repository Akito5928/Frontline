package com.frontline.match;

/** BOTs fill the missing slots of a team (MASTER_SPEC 2.3). */
public final class RosterPlanner {
    private RosterPlanner() {}

    public static int botsNeeded(int teamSize, int humansOnTeam) {
        return Math.max(0, teamSize - humansOnTeam);
    }
}
