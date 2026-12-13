package com.frontline.match;

/**
 * Tunable Frontline values. Defaults follow DECISIONS_AND_ASSUMPTIONS.md section 2.1.
 * All durations are in server ticks (20 ticks = 1 second). Invalid data is rejected.
 */
public record FrontlineConfig(
        int initialTickets,
        int ticketsPerAttackerDeath,
        int ticketRestoreOnSector,
        int maxTickets,
        int matchDurationTicks,
        double captureRadius,
        int captureDurationTicks,
        double maxCaptureSpeedMultiplier,
        double extraCapturerBonus,
        int emptyDecayDelayTicks,
        int decayDurationTicks,
        int respawnDelayTicks,
        int spawnProtectionTicks,
        double spawnDangerRadius,
        int squadSpawnQuietTicks) {

    public FrontlineConfig {
        require(maxTickets > 0, "maxTickets must be > 0");
        require(initialTickets > 0 && initialTickets <= maxTickets, "initialTickets must be in 1..maxTickets");
        require(ticketsPerAttackerDeath > 0, "ticketsPerAttackerDeath must be > 0");
        require(ticketRestoreOnSector >= 0, "ticketRestoreOnSector must be >= 0");
        require(matchDurationTicks > 0, "matchDurationTicks must be > 0");
        require(captureRadius > 0, "captureRadius must be > 0");
        require(captureDurationTicks > 0, "captureDurationTicks must be > 0");
        require(maxCaptureSpeedMultiplier >= 1.0, "maxCaptureSpeedMultiplier must be >= 1");
        require(extraCapturerBonus >= 0, "extraCapturerBonus must be >= 0");
        require(emptyDecayDelayTicks >= 0, "emptyDecayDelayTicks must be >= 0");
        require(decayDurationTicks > 0, "decayDurationTicks must be > 0");
        require(respawnDelayTicks >= 0, "respawnDelayTicks must be >= 0");
        require(spawnProtectionTicks >= 0, "spawnProtectionTicks must be >= 0");
        require(spawnDangerRadius >= 0, "spawnDangerRadius must be >= 0");
        require(squadSpawnQuietTicks >= 0, "squadSpawnQuietTicks must be >= 0");
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new IllegalArgumentException(message);
        }
    }

    public static FrontlineConfig defaults() {
        return new FrontlineConfig(
                300, 1, 50, 300,
                20 * 60 * 20,   // 20 minutes
                8.0, 30 * 20,   // radius 8 blocks, 30 s capture
                2.0, 0.5,       // speed scales with capturers, capped
                10 * 20, 60 * 20,
                8 * 20,         // respawn 8 s
                2 * 20,         // spawn protection 2 s
                12.0,           // enemy-near spawn radius
                5 * 20);        // squad-leader quiet period 5 s
    }

    public FrontlineConfig withInitialTickets(int v) {
        return new FrontlineConfig(v, ticketsPerAttackerDeath, ticketRestoreOnSector, maxTickets, matchDurationTicks,
                captureRadius, captureDurationTicks, maxCaptureSpeedMultiplier, extraCapturerBonus,
                emptyDecayDelayTicks, decayDurationTicks, respawnDelayTicks, spawnProtectionTicks,
                spawnDangerRadius, squadSpawnQuietTicks);
    }

    public FrontlineConfig withMatchDurationTicks(int v) {
        return new FrontlineConfig(initialTickets, ticketsPerAttackerDeath, ticketRestoreOnSector, maxTickets, v,
                captureRadius, captureDurationTicks, maxCaptureSpeedMultiplier, extraCapturerBonus,
                emptyDecayDelayTicks, decayDurationTicks, respawnDelayTicks, spawnProtectionTicks,
                spawnDangerRadius, squadSpawnQuietTicks);
    }

    public FrontlineConfig withCaptureDurationTicks(int v) {
        return new FrontlineConfig(initialTickets, ticketsPerAttackerDeath, ticketRestoreOnSector, maxTickets,
                matchDurationTicks, captureRadius, v, maxCaptureSpeedMultiplier, extraCapturerBonus,
                emptyDecayDelayTicks, decayDurationTicks, respawnDelayTicks, spawnProtectionTicks,
                spawnDangerRadius, squadSpawnQuietTicks);
    }
}
