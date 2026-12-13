package com.frontline.bot;

/** Difficulty is expressed through behaviour values, never through extra HP (MASTER_SPEC 8.4). */
public record BotProfile(int reactionTicks, int perceptionTicks, int navigationTicks,
                         float aimErrorDegrees, int burstShots, int pauseTicks, int reloadTicks) {
    public static BotProfile normal() {
        return new BotProfile(12, 10, 8, 4.0F, 5, 12, 60);
    }
}
