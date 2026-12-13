package com.frontline.objective;

import com.frontline.match.FrontlineConfig;

/**
 * Server-side capture logic for one Frontline objective. Pure logic: the caller counts players
 * inside the capture radius and passes the counts to {@link #tick(int, int)} once per server tick.
 *
 * Rules (MASTER_SPEC 4.1): contested = progress frozen; nobody inside = progress frozen, then
 * decays after a delay; defenders alone push the progress back; capture speed scales with
 * the number of attackers (capped).
 */
public final class CapturePoint {
    public enum State { NEUTRAL, CAPTURING, CONTESTED, DECAYING, CAPTURED }

    public enum Event { NONE, CAPTURED }

    /** Absorbs floating point accumulation error (e.g. 10 x 0.1 = 0.9999999999999999). */
    private static final double EPSILON = 1e-9;

    private final String id;
    private final FrontlineConfig config;
    private double progress;
    private int emptyTicks;
    private State state = State.NEUTRAL;

    public CapturePoint(String id, FrontlineConfig config) {
        this.id = id;
        this.config = config;
    }

    public String id() {
        return id;
    }

    public double radius() {
        return config.captureRadius();
    }

    /** 0.0 .. 1.0 attacker capture progress. */
    public double progress() {
        return progress;
    }

    public State state() {
        return state;
    }

    public boolean isCaptured() {
        return state == State.CAPTURED;
    }

    public Event tick(int attackersInside, int defendersInside) {
        if (state == State.CAPTURED) {
            return Event.NONE;
        }
        if (attackersInside > 0 && defendersInside > 0) {
            state = State.CONTESTED;
            emptyTicks = 0;
            return Event.NONE;
        }
        if (attackersInside > 0) {
            emptyTicks = 0;
            double speed = Math.min(config.maxCaptureSpeedMultiplier(),
                    1.0 + config.extraCapturerBonus() * (attackersInside - 1));
            progress += speed / config.captureDurationTicks();
            if (progress >= 1.0 - EPSILON) {
                progress = 1.0;
                state = State.CAPTURED;
                return Event.CAPTURED;
            }
            state = State.CAPTURING;
            return Event.NONE;
        }
        if (defendersInside > 0) {
            emptyTicks = 0;
            regress(1.0 / config.captureDurationTicks());
            return Event.NONE;
        }
        emptyTicks++;
        if (emptyTicks > config.emptyDecayDelayTicks()) {
            regress(1.0 / config.decayDurationTicks());
        }
        return Event.NONE;
    }

    private void regress(double amount) {
        progress = Math.max(0.0, progress - amount);
        state = progress > 0.0 ? State.DECAYING : State.NEUTRAL;
    }
}
