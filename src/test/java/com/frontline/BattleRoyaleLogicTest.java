package com.frontline;

import com.frontline.mode.battleroyale.BattleRoyaleMatch;
import com.frontline.mode.battleroyale.BattleRoyaleMatch.MemberState;
import com.frontline.mode.battleroyale.BattleRoyaleMatch.Mode;
import com.frontline.mode.battleroyale.LootTable;
import com.frontline.mode.battleroyale.SafeZone;
import com.frontline.mode.battleroyale.ZonePhase;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BattleRoyaleLogicTest {
    private Map<String, List<String>> squads() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("T1", List.of("a1", "a2"));
        m.put("T2", List.of("b1", "b2"));
        m.put("T3", List.of("c1", "c2"));
        return m;
    }

    @Test
    void soloHasNoDownedState() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("p1", List.of("p1")); m.put("p2", List.of("p2")); m.put("p3", List.of("p3"));
        BattleRoyaleMatch br = new BattleRoyaleMatch(Mode.SOLO, m);
        br.onLethalDamage("p1");
        assertEquals(MemberState.ELIMINATED, br.stateOf("p1"));
        assertEquals(3, (int) br.placementOf("p1"));
        br.onLethalDamage("p2");
        assertTrue(br.isFinished());
        assertEquals("p3", br.winner());
        assertEquals(2, (int) br.placementOf("p2"));
        assertEquals(1, (int) br.placementOf("p3"));
    }

    @Test
    void duoDownReviveAndBleedOut() {
        BattleRoyaleMatch br = new BattleRoyaleMatch(Mode.DUO, squads());
        br.onLethalDamage("a1");
        assertEquals(MemberState.DOWNED, br.stateOf("a1"));
        assertTrue(br.revive("a1"));
        assertEquals(MemberState.ALIVE, br.stateOf("a1"));
        br.onLethalDamage("a1");
        br.bleedOut("a1");
        assertEquals(MemberState.ELIMINATED, br.stateOf("a1"));
        assertEquals(MemberState.ALIVE, br.stateOf("a2"));
        assertEquals(3, br.teamsAlive());
    }

    @Test
    void teamWipeEliminatesDownedMateAndSetsPlacement() {
        BattleRoyaleMatch br = new BattleRoyaleMatch(Mode.DUO, squads());
        br.onLethalDamage("a1");          // a1 downed
        br.onLethalDamage("a2");          // last alive of the team -> team wiped
        assertEquals(MemberState.ELIMINATED, br.stateOf("a1"));
        assertEquals(3, (int) br.placementOf("T1"));
        assertEquals(2, br.teamsAlive());
        br.onLethalDamage("b1");
        br.onLethalDamage("b2");
        assertTrue(br.isFinished());
        assertEquals("T3", br.winner());
        assertEquals(2, (int) br.placementOf("T2"));
    }

    @Test
    void invalidTeamSizeRejected() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("T1", List.of("a", "b", "c")); m.put("T2", List.of("d"));
        assertThrows(IllegalArgumentException.class, () -> new BattleRoyaleMatch(Mode.DUO, m));
    }

    @Test
    void zoneShrinksInsideItselfAndEnds() {
        SafeZone z = new SafeZone(0, 0, 500, List.of(
                new ZonePhase(100, 200, 250, 1.0), new ZonePhase(100, 200, 100, 2.0), new ZonePhase(50, 100, 10, 5.0)), 42L);
        assertEquals(SafeZone.Stage.WAITING, z.stage());
        double nextR = z.nextRadius();
        double d = Math.hypot(z.nextCenterX(), z.nextCenterZ());
        assertTrue(d + nextR <= 500 + 1e-6);          // next circle fits in the current one
        assertFalse(z.isOutside(0, 0));
        int guard = 0;
        double prev = z.radius();
        while (z.stage() != SafeZone.Stage.DONE && guard++ < 10_000) {
            z.tick();
            assertTrue(z.radius() <= prev + 1e-9);
            prev = z.radius();
        }
        assertEquals(SafeZone.Stage.DONE, z.stage());
        assertEquals(10.0, z.radius(), 1e-6);
        assertEquals(5.0 / 20.0, z.damagePerTick(), 1e-9);
        assertTrue(z.isOutside(z.centerX() + 11, z.centerZ()));
        assertFalse(z.isOutside(z.centerX() + 9, z.centerZ()));
    }

    @Test
    void zoneMustShrinkEveryPhase() {
        assertThrows(IllegalArgumentException.class,
                () -> new SafeZone(0, 0, 100, List.of(new ZonePhase(10, 10, 100, 1.0)), 1L));
    }

    @Test
    void lootRollsRespectWeightsAndCounts() {
        LootTable t = new LootTable(List.of(
                new LootTable.Entry("common", 90, 1, 1), new LootTable.Entry("rare", 10, 2, 4)));
        Random r = new Random(7);
        int rare = 0;
        for (int i = 0; i < 10_000; i++) {
            LootTable.Drop d = t.roll(r);
            if (d.itemId().equals("rare")) {
                rare++;
                assertTrue(d.count() >= 2 && d.count() <= 4);
            } else {
                assertEquals(1, d.count());
            }
        }
        assertTrue(rare > 800 && rare < 1200);
    }
}
