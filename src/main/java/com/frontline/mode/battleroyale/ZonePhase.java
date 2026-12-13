package com.frontline.mode.battleroyale;

/** One safe-zone phase: wait (next zone is shown), then shrink to endRadius. Data driven. */
public record ZonePhase(int waitTicks, int shrinkTicks, double endRadius, double damagePerSecond) {
    public ZonePhase {
        if (waitTicks < 0 || shrinkTicks <= 0 || endRadius < 0 || damagePerSecond < 0) {
            throw new IllegalArgumentException("invalid zone phase");
        }
    }
}
