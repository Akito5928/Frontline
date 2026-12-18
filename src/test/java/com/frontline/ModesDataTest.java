package com.frontline;

import com.frontline.bot.BotProfile;
import com.frontline.game.StartParams;
import com.frontline.loadout.ClassDefinition;
import com.frontline.map.StandoffMap;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ModesDataTest {
    @Test
    void classGadgetsKeepOrderAndBotPool() {
        Map<String, Integer> g = new LinkedHashMap<>();
        g.put("ammo_box", 3);
        g.put("sandbags", 2);
        ClassDefinition c = new ClassDefinition("support", List.of("a", "b", "c"), "s", 50, 2, g, 2);
        assertEquals(List.of("ammo_box", "sandbags"), List.copyOf(c.gadgets().keySet()));
        assertEquals(List.of("a", "b"), c.botPrimaries());
        assertEquals(3, new ClassDefinition("x", List.of("a", "b", "c"), "s").botPrimaries().size());
        assertEquals(1, new ClassDefinition("x", List.of("a"), "s", 50, 2, Map.of(), 0).botPool());
        assertThrows(UnsupportedOperationException.class, () -> c.gadgets().put("x", 1));
    }

    @Test
    void eliteIsBetterThanEasyWithoutExtraHp() {
        BotProfile easy = BotProfile.byName("easy");
        BotProfile elite = BotProfile.byName("elite");
        assertTrue(elite.reactionTicks() < easy.reactionTicks());
        assertTrue(elite.aimErrorDegrees() < easy.aimErrorDegrees());
        assertTrue(elite.coverPreference() > easy.coverPreference());
        assertTrue(elite.awareness() <= 1.0 && elite.fovDegrees() < 180);   // never omniscient
        assertNull(BotProfile.byName("godmode"));
    }

    @Test
    void startParamsDefensiveCopyAndModeKeys() {
        java.util.ArrayList<String> att = new java.util.ArrayList<>(List.of("a"));
        StartParams p = new StartParams(1, 0, "assault", "x", 40, "normal", 0, 4, att);
        att.add("b");
        assertEquals(1, p.attachments().size());
        assertEquals("battleroyale", StartParams.modeKey(StartParams.BATTLE_ROYALE));
        assertEquals("standoff", StartParams.modeKey(2));
        assertEquals("frontline", StartParams.modeKey(0));
        assertEquals(0, new StartParams(0, 0, "a", "b", 4, "easy", 0, 0, null).attachments().size());
    }

    @Test
    void standoffMapValidation() {
        StandoffMap.Spot h1 = new StandoffMap.Spot("H1", -10, 0);
        StandoffMap.Spot h2 = new StandoffMap.Spot("H2", 10, 0);
        StandoffMap.Spot n1 = new StandoffMap.Spot("N1", 0, 0);
        StandoffMap m = new StandoffMap("t", -20, 20, -20, 20, List.of(h1, h2), List.of(n1));
        assertEquals(2, m.maxTeams());
        assertThrows(IllegalArgumentException.class, () -> new StandoffMap("t", -20, 20, -20, 20, List.of(h1), List.of(n1)));
        assertThrows(IllegalArgumentException.class, () -> new StandoffMap("t", -20, 20, -20, 20, List.of(h1, h2), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new StandoffMap("t", -20, 20, -20, 20, List.of(h1, h2),
                List.of(new StandoffMap.Spot("H1", 0, 0))));      // duplicate id
        assertThrows(IllegalArgumentException.class, () -> new StandoffMap("t", -20, 20, -20, 20, List.of(h1, h2),
                List.of(new StandoffMap.Spot("N9", 99, 0))));     // outside bounds
    }

    @Test
    void squadsKeepTeamsApartForAnyTeamCount() {
        com.frontline.squad.SquadManager m = new com.frontline.squad.SquadManager();
        for (int t = 0; t < 5; t++) {
            m.assign(t, "a" + t);
            m.assign(t, "b" + t);
        }
        assertEquals(5, m.squads().size());                       // five teams -> five separate squads
        assertEquals(2, m.squadOf("a3").members().size());
        assertEquals(3, m.squadOf("a3").teamId());
    }

    @Test
    void battleRoyaleForceEliminateAndZoneCountdown() {
        java.util.Map<String, List<String>> teams = new java.util.LinkedHashMap<>();
        teams.put("T0", List.of("a", "b"));
        teams.put("T1", List.of("c", "d"));
        com.frontline.mode.battleroyale.BattleRoyaleMatch br = new com.frontline.mode.battleroyale.BattleRoyaleMatch(
                com.frontline.mode.battleroyale.BattleRoyaleMatch.Mode.DUO, teams);
        br.forceEliminate("a");                                   // a BOT dies outright even though b is alive
        assertEquals(com.frontline.mode.battleroyale.BattleRoyaleMatch.MemberState.ELIMINATED, br.stateOf("a"));
        assertEquals(com.frontline.mode.battleroyale.BattleRoyaleMatch.MemberState.ALIVE, br.stateOf("b"));
        com.frontline.mode.battleroyale.SafeZone z = new com.frontline.mode.battleroyale.SafeZone(0, 0, 200,
                List.of(new com.frontline.mode.battleroyale.ZonePhase(100, 50, 100, 1.0)), 1L);
        assertEquals(100, z.stageTicksRemaining());
        for (int i = 0; i < 40; i++) z.tick();
        assertEquals(60, z.stageTicksRemaining());
    }
}
