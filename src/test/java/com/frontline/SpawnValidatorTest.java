package com.frontline;

import com.frontline.spawn.Position;
import com.frontline.spawn.SpawnValidator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpawnValidatorTest {
    @Test
    void enemyWithinTwelveBlocksIsUnsafe() {
        Position spawn = new Position(0, 64, 0);
        assertFalse(SpawnValidator.isSafe(spawn, List.of(new Position(11, 64, 0)), 12.0));
        assertTrue(SpawnValidator.isSafe(spawn, List.of(new Position(13, 64, 0)), 12.0));
        assertTrue(SpawnValidator.isSafe(spawn, List.of(), 12.0));
    }

    @Test
    void leaderSpawnNeedsQuietPeriod() {
        long never = Long.MIN_VALUE / 2;
        assertTrue(SpawnValidator.canSpawnOnLeader(true, 1000, never, never, 100));
        assertFalse(SpawnValidator.canSpawnOnLeader(true, 1000, 950, never, 100));
        assertFalse(SpawnValidator.canSpawnOnLeader(true, 1000, never, 950, 100));
        assertTrue(SpawnValidator.canSpawnOnLeader(true, 1000, 900, 900, 100));
        assertFalse(SpawnValidator.canSpawnOnLeader(false, 1000, never, never, 100));
    }
}
