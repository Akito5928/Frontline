package com.frontline.bot;

/**
 * Difficulty is expressed through behaviour only, never through extra HP or wall-hacks (MASTER_SPEC 8.4).
 * coverPreference / strafeSkill / awareness are 0..1. detectionRange is in blocks, fov in degrees.
 */
public record BotProfile(int reactionTicks, int perceptionTicks, int navigationTicks, float aimErrorDegrees,
                         int burstShots, int pauseTicks, int reloadTicks,
                         double coverPreference, double strafeSkill, double awareness,
                         double detectionRange, double fovDegrees, double retreatHpFraction) {

    public static BotProfile easy() {
        return new BotProfile(30, 12, 10, 9.0F, 3, 24, 80, 0.1, 0.1, 0.2, 40, 100, 0.25);
    }

    public static BotProfile normal() {
        return new BotProfile(14, 10, 8, 4.5F, 5, 12, 60, 0.4, 0.4, 0.5, 55, 110, 0.30);
    }

    public static BotProfile hard() {
        return new BotProfile(7, 8, 6, 2.2F, 7, 7, 48, 0.7, 0.7, 0.8, 70, 120, 0.35);
    }

    /** Plays like a good human: fast, accurate, uses cover and teamwork. Still needs line of sight. */
    public static BotProfile elite() {
        return new BotProfile(4, 6, 5, 1.2F, 8, 4, 40, 0.95, 0.95, 1.0, 80, 130, 0.40);
    }

    /** Returns null for an unknown name. */
    public static BotProfile byName(String name) {
        return switch (name) {
            case "easy" -> easy();
            case "normal" -> normal();
            case "hard" -> hard();
            case "elite" -> elite();
            default -> null;
        };
    }
}
