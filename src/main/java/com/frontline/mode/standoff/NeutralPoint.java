package com.frontline.mode.standoff;

/**
 * A neutral objective for N teams. Exactly one team inside = it captures (speed scales with numbers, capped);
 * several teams inside = contested (frozen); nobody inside = capture progress slowly decays.
 */
public final class NeutralPoint {
    public static final int NO_TEAM = -1;

    private final String id;
    private final int captureTicks;
    private int owner = NO_TEAM;
    private int capturingTeam = NO_TEAM;
    private double progress;

    public NeutralPoint(String id, int captureTicks) {
        if (captureTicks <= 0) {
            throw new IllegalArgumentException("captureTicks must be > 0");
        }
        this.id = id;
        this.captureTicks = captureTicks;
    }

    public String id() { return id; }
    public int owner() { return owner; }
    public int capturingTeam() { return capturingTeam; }
    public double progress() { return progress; }

    /** @param counts players per team index inside the point. Returns true if the owner changed. */
    public boolean tick(int[] counts) {
        int present = 0;
        int only = NO_TEAM;
        for (int t = 0; t < counts.length; t++) {
            if (counts[t] > 0) {
                present++;
                only = t;
            }
        }
        if (present > 1) {
            return false;                                   // contested
        }
        if (present == 0) {
            if (capturingTeam != NO_TEAM) {
                progress = Math.max(0.0, progress - 1.0 / (captureTicks * 2.0));
                if (progress == 0.0) {
                    capturingTeam = NO_TEAM;
                }
            }
            return false;
        }
        if (only == owner) {
            capturingTeam = NO_TEAM;                        // owner standing on its own point cancels enemy progress
            progress = 0.0;
            return false;
        }
        if (capturingTeam != only) {
            capturingTeam = only;
            progress = 0.0;
        }
        double speed = Math.min(2.0, 1.0 + 0.5 * (counts[only] - 1));
        progress += speed / captureTicks;
        if (progress >= 1.0 - 1e-9) {
            owner = only;
            capturingTeam = NO_TEAM;
            progress = 0.0;
            return true;
        }
        return false;
    }
}
