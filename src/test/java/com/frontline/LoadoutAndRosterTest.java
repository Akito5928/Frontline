package com.frontline;

import com.frontline.game.ArenaLayout;
import com.frontline.loadout.ClassDefinition;
import com.frontline.loadout.LoadoutValidator;
import com.frontline.bot.BotProfile;
import com.frontline.match.RosterPlanner;
import com.frontline.team.Team;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LoadoutAndRosterTest {
    @Test
    void loadoutOnlyAllowsClassWeapons() {
        ClassDefinition c = new ClassDefinition("assault", List.of("a:x", "a:y"), "a:s");
        assertTrue(LoadoutValidator.isValid(c, "a:x"));
        assertFalse(LoadoutValidator.isValid(c, "a:z"));
        assertFalse(LoadoutValidator.isValid(null, "a:x"));
        assertFalse(LoadoutValidator.isValid(c, null));
    }

    @Test
    void botsFillMissingSlots() {
        assertEquals(3, RosterPlanner.botsNeeded(4, 1));
        assertEquals(4, RosterPlanner.botsNeeded(4, 0));
        assertEquals(0, RosterPlanner.botsNeeded(4, 6));
    }

    @Test
    void arenaLayoutPutsObjectivesBetweenSpawns() {
        ArenaLayout l = new ArenaLayout(100, 64, -50);
        assertEquals(63, l.floorY());
        assertTrue(l.spawnCenterX(Team.ATTACKERS) < l.objectiveX(0));
        assertTrue(l.objectiveX(0) < l.objectiveX(1));
        assertTrue(l.objectiveX(1) < l.objectiveX(2));
        assertTrue(l.objectiveX(2) < l.spawnCenterX(Team.DEFENDERS));
    }

    @Test
    void attackersGetForwardSpawnBehindCapturedObjective() {
        ArenaLayout l = new ArenaLayout(0, 64, 0);
        assertTrue(l.forwardSpawnX(1) < l.objectiveX(0));
        assertTrue(l.forwardSpawnX(2) > l.objectiveX(0));
        assertTrue(l.forwardSpawnX(2) < l.objectiveX(1));
        // defenders spawn well outside the capture radius (8) of the last objective
        assertTrue(l.spawnCenterX(Team.DEFENDERS) - l.objectiveCenterX(2) > 20);
    }

    @Test
    void difficultyIsBehaviourNotHealth() {
        BotProfile easy = BotProfile.byName("easy");
        BotProfile hard = BotProfile.byName("hard");
        assertTrue(easy.reactionTicks() > hard.reactionTicks());
        assertTrue(easy.aimErrorDegrees() > hard.aimErrorDegrees());
        assertNull(BotProfile.byName("nightmare"));
    }
}
