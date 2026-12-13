package com.frontline.bot;

/** Difficulty is expressed through behaviour values, never through extra HP (MASTER_SPEC 8.4). */
public record BotProfile(int reactionTicks, int perceptionTicks, int navigationTicks,
                         float aimErrorDegrees, int burstShots, int pauseTicks, int reloadTicks) {
    public static BotProfile easy() {
        return new BotProfile(30, 12, 10, 9.0F, 3, 24, 80);
    }

    public static BotProfile normal() {
        return new BotProfile(12, 10, 8, 4.0F, 5, 12, 60);
    }

    public static BotProfile hard() {
        return new BotProfile(6, 8, 6, 2.0F, 7, 8, 45);
    }

    /** Returns null for an unknown name. */
    public static BotProfile byName(String name) {
        return switch (name) {
            case "easy" -> easy();
            case "normal" -> normal();
            case "hard" -> hard();
            default -> null;
        };
    }
}
