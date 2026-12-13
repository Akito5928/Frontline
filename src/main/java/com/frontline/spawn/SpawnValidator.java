package com.frontline.spawn;

import java.util.Collection;

/** Server-side spawn checks (MASTER_SPEC 4.1 Respawn). Pure logic. */
public final class SpawnValidator {
    private SpawnValidator() {}

    /** A spawn is unsafe when any enemy is within {@code dangerRadius} blocks. */
    public static boolean isSafe(Position spawn, Collection<Position> enemies, double dangerRadius) {
        for (Position enemy : enemies) {
            if (spawn.distanceTo(enemy) <= dangerRadius) {
                return false;
            }
        }
        return true;
    }

    /**
     * A squad leader can be used as a spawn only if alive and neither damaged nor attacking within
     * the quiet period. Use a negative tick (e.g. Long.MIN_VALUE/2) for "never".
     */
    public static boolean canSpawnOnLeader(boolean leaderAlive, long nowTick, long lastDamagedTick,
                                           long lastAttackTick, int quietTicks) {
        if (!leaderAlive) {
            return false;
        }
        return nowTick - lastDamagedTick >= quietTicks && nowTick - lastAttackTick >= quietTicks;
    }
}
