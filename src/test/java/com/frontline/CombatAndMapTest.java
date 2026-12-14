package com.frontline;

import com.frontline.combat.ArmorModel;
import com.frontline.combat.HealthScale;
import com.frontline.game.ArenaLayout;
import com.frontline.map.MapDefinition;
import com.frontline.map.ObjectiveDef;
import com.frontline.team.Team;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CombatAndMapTest {
    @Test
    void healthDisplaysOnHundredScale() {
        assertEquals(100, HealthScale.toFl(20, 20));
        assertEquals(50, HealthScale.toFl(10, 20));
        assertEquals(5, HealthScale.toFl(1, 20));
        assertEquals(0, HealthScale.toFl(0, 20));
    }

    @Test
    void armorAbsorbsHalfThenRunsOut() {
        ArmorModel a = ArmorModel.standard(50);
        assertEquals(10.0, a.absorb(20.0), 1e-9);   // 10 absorbed, 10 through
        assertEquals(40, a.armor());
        // keep shooting until armor is gone
        for (int i = 0; i < 10; i++) a.absorb(20.0);
        assertEquals(0, a.armor());
        assertEquals(20.0, a.absorb(20.0), 1e-9);   // no armor: full damage
        assertEquals(0.0, a.absorb(-5.0), 1e-9);
    }

    private MapDefinition map() {
        return new MapDefinition("t", -10, 250, -45, 45, 6, List.of(
                new ObjectiveDef("1A", 0, 55, -18), new ObjectiveDef("1B", 0, 55, 18),
                new ObjectiveDef("2A", 1, 125, -20), new ObjectiveDef("2B", 1, 125, 20),
                new ObjectiveDef("HQ", 2, 200, 0)));
    }

    @Test
    void mapValidation() {
        MapDefinition m = map();
        assertEquals(3, m.sectorCount());
        assertEquals(2, m.objectivesIn(0).size());
        assertThrows(IllegalArgumentException.class, () -> new MapDefinition("x", 0, 10, 0, 10, 1, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new MapDefinition("x", 0, 10, 0, 10, 1,
                List.of(new ObjectiveDef("a", 0, 5, 5), new ObjectiveDef("a", 0, 6, 6))));       // duplicate id
        assertThrows(IllegalArgumentException.class, () -> new MapDefinition("x", 0, 10, 0, 10, 1,
                List.of(new ObjectiveDef("a", 0, 5, 5), new ObjectiveDef("b", 2, 6, 6))));       // sector 1 missing
        assertThrows(IllegalArgumentException.class, () -> new MapDefinition("x", 0, 10, 0, 10, 1,
                List.of(new ObjectiveDef("a", 0, 50, 5))));                                        // outside bounds
    }

    @Test
    void spawnsFollowTheFrontAndStayNearEachOther() {
        ArenaLayout l = new ArenaLayout(map(), 1000, 64, 2000);
        assertEquals(63, l.floorY());
        double hq = l.attackerSpawnX(0);
        assertTrue(hq < l.sectorCenterX(0));
        for (int s = 0; s < 3; s++) {
            double att = l.spawnX(Team.ATTACKERS, s);
            double def = l.spawnX(Team.DEFENDERS, s);
            assertTrue(att < l.sectorCenterX(s));                 // attackers start before the sector
            assertTrue(def > l.sectorCenterX(s) + 8.0);           // defenders are outside the capture radius
            assertTrue(def - att < 130.0);                        // both within entity-ticking range of each other
        }
        // after clearing sector 0 attackers respawn behind that sector
        assertTrue(l.attackerSpawnX(1) < l.sectorCenterX(0));
        assertTrue(l.attackerSpawnX(1) > l.attackerSpawnX(0));
    }
}
