package com.frontline.game;

import com.frontline.team.Team;

/**
 * Geometry of the generated compact arena. Pure numbers (no Minecraft classes) so it can be unit tested.
 * Attackers start at the low-X end, defenders at the high-X end; objectives A, B, C lie along +X.
 */
public record ArenaLayout(int x0, int standY, int z0) {
    public static final int OBJECTIVE_COUNT = 3;
    public static final int HALF_WIDTH = 20;
    public static final int LENGTH = 125;

    public int floorY() {
        return standY - 1;
    }

    public double objectiveX(int index) {
        return x0 + 30 + 30 * index;
    }

    public double objectiveCenterX(int index) {
        return objectiveX(index) + 0.5;
    }

    public double centerZ() {
        return z0 + 0.5;
    }

    public double spawnCenterX(Team team) {
        return team == Team.ATTACKERS ? x0 + 4.5 : x0 + 118.5;
    }

    /** Attackers respawn behind the most recently captured objective (MASTER_SPEC 4.1 forward spawn). */
    public double forwardSpawnX(int capturedCount) {
        return objectiveCenterX(capturedCount - 1) - 10.0;
    }

    public float spawnYaw(Team team) {
        // Minecraft yaw: -90 faces +X, 90 faces -X
        return team == Team.ATTACKERS ? -90.0F : 90.0F;
    }
}
