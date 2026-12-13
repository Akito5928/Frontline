package com.frontline.score;

/** Contribution scoring (MASTER_SPEC 4.1). Objective and squad play are worth more than kills per action count. Values are tunable. */
public enum ScoreEvent {
    KILL(100), ASSIST(50), CAPTURE(200), DEFENSE(75), SQUAD_SUPPORT(25),
    REVIVE(100), HEAL(25), RESUPPLY(25), SPOTTING(10);

    private final int points;

    ScoreEvent(int points) {
        this.points = points;
    }

    public int points() {
        return points;
    }
}
