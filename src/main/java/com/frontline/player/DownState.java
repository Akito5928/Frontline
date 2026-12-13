package com.frontline.player;

/**
 * Downed -> revived / bled out. The bleed-out timer pauses while a valid revive is in progress.
 * A revive is interrupted when the reviver becomes invalid (e.g. takes damage) and progress resets.
 */
public final class DownState {
    public enum Outcome { NONE, REVIVED, BLED_OUT }

    private final int reviveTicks;
    private final double reviveHealthFraction;
    private int downRemaining;
    private int reviveProgress;
    private boolean reviving;
    private boolean finished;

    public DownState(int downTicks, int reviveTicks, double reviveHealthFraction) {
        if (downTicks <= 0 || reviveTicks <= 0 || reviveHealthFraction <= 0 || reviveHealthFraction > 1) {
            throw new IllegalArgumentException("invalid down/revive values");
        }
        this.downRemaining = downTicks;
        this.reviveTicks = reviveTicks;
        this.reviveHealthFraction = reviveHealthFraction;
    }

    /** Frontline: 8 s window, 4 s revive, 35% HP (MASTER_SPEC 4.1). */
    public static DownState frontline() {
        return new DownState(8 * 20, 4 * 20, 0.35);
    }

    /** Battle Royale: 30 s window, 6 s revive (MASTER_SPEC 4.2). HP fraction is an assumption (35%). */
    public static DownState battleRoyale() {
        return new DownState(30 * 20, 6 * 20, 0.35);
    }

    public double reviveHealthFraction() { return reviveHealthFraction; }
    public boolean isReviving() { return reviving; }
    public int downRemainingTicks() { return downRemaining; }
    public int reviveProgressTicks() { return reviveProgress; }

    public boolean startRevive() {
        if (finished) {
            return false;
        }
        reviving = true;
        return true;
    }

    public void interruptRevive() {
        reviving = false;
        reviveProgress = 0;
    }

    public Outcome tick(boolean reviverValid) {
        if (finished) {
            return Outcome.NONE;
        }
        if (reviving) {
            if (reviverValid) {
                if (++reviveProgress >= reviveTicks) {
                    finished = true;
                    return Outcome.REVIVED;
                }
                return Outcome.NONE;
            }
            interruptRevive();
        }
        if (--downRemaining <= 0) {
            finished = true;
            return Outcome.BLED_OUT;
        }
        return Outcome.NONE;
    }
}
