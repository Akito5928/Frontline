package com.frontline.game;

import java.util.List;

/**
 * Everything a player chose before deploying. The server validates every field again.
 * mode: 0 Frontline, 1 Battle Royale, 2 Standoff.
 * size: Frontline/Standoff = players per team (4..32); Battle Royale = total participants.
 * format: Frontline = unused; Standoff = number of teams (2..5); Battle Royale = 1 solo, 2 duo, 4 squad.
 * side: Frontline only (0 attackers, 1 defenders).
 */
public record StartParams(int mode, int side, String classId, String primaryId, int size, String difficulty,
                          int faction, int format, List<String> attachments) {

    public static final int FRONTLINE = 0;
    public static final int BATTLE_ROYALE = 1;
    public static final int STANDOFF = 2;

    public StartParams {
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }

    public static String modeKey(int mode) {
        return switch (mode) {
            case BATTLE_ROYALE -> "battleroyale";
            case STANDOFF -> "standoff";
            default -> "frontline";
        };
    }
}
