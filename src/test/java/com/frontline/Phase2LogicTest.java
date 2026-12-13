package com.frontline;

import com.frontline.ping.PingBoard;
import com.frontline.ping.PingType;
import com.frontline.player.DownState;
import com.frontline.score.AssistTracker;
import com.frontline.score.ScoreEvent;
import com.frontline.score.ScoreTable;
import com.frontline.squad.SquadManager;
import com.frontline.team.Team;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Phase2LogicTest {
    @Test
    void squadsHoldFourAndLeaderSucceeds() {
        SquadManager m = new SquadManager();
        for (int i = 0; i < 5; i++) m.assign(Team.ATTACKERS, "a" + i);
        m.assign(Team.DEFENDERS, "d0");
        assertEquals(3, m.squads().size());
        assertEquals(4, m.squadOf("a0").members().size());
        assertTrue(m.isLeader("a0"));
        m.remove("a0");
        assertTrue(m.isLeader("a1"));
        assertEquals(3, m.squadOf("a1").members().size());
        assertThrows(IllegalArgumentException.class, () -> m.assign(Team.ATTACKERS, "a1"));
    }

    @Test
    void reviveCompletesInFourSecondsAndBleedPauses() {
        DownState d = DownState.frontline();
        for (int i = 0; i < 100; i++) assertEquals(DownState.Outcome.NONE, d.tick(false));
        int before = d.downRemainingTicks();
        d.startRevive();
        for (int i = 0; i < 79; i++) assertEquals(DownState.Outcome.NONE, d.tick(true));
        assertEquals(before, d.downRemainingTicks());
        assertEquals(DownState.Outcome.REVIVED, d.tick(true));
        assertEquals(0.35, d.reviveHealthFraction(), 1e-9);
    }

    @Test
    void bleedOutAfterEightSeconds() {
        DownState d = DownState.frontline();
        DownState.Outcome o = DownState.Outcome.NONE;
        int ticks = 0;
        while (o == DownState.Outcome.NONE) { o = d.tick(false); ticks++; }
        assertEquals(DownState.Outcome.BLED_OUT, o);
        assertEquals(160, ticks);
    }

    @Test
    void interruptedReviveResetsProgress() {
        DownState d = DownState.frontline();
        d.startRevive();
        for (int i = 0; i < 50; i++) d.tick(true);
        d.tick(false);
        assertEquals(0, d.reviveProgressTicks());
        assertFalse(d.isReviving());
    }

    @Test
    void pingCooldownAndExpiry() {
        PingBoard b = PingBoard.defaults();
        assertTrue(b.add("p1", 0, PingType.ENEMY, 1, 2, 3, 100));
        assertFalse(b.add("p1", 0, PingType.MOVE, 1, 2, 3, 105));
        assertTrue(b.add("p1", 0, PingType.MOVE, 4, 5, 6, 110));
        assertEquals(1, b.active(0, 111).size());
        assertEquals(0, b.active(1, 111).size());
        assertEquals(0, b.active(0, 110 + 200).size());
    }

    @Test
    void scoreAndAssists() {
        ScoreTable t = new ScoreTable();
        t.add("a", ScoreEvent.KILL);
        t.add("b", ScoreEvent.CAPTURE);
        t.add("b", ScoreEvent.REVIVE);
        assertEquals("b", t.leaderboard().get(0));
        assertEquals(100, t.total("a"));
        AssistTracker at = new AssistTracker(200);
        at.recordDamage("v", "x", 10);
        at.recordDamage("v", "killer", 20);
        at.recordDamage("v", "old", -500);
        var assisters = at.assistersOnKill("v", "killer", 100);
        assertTrue(assisters.contains("x"));
        assertFalse(assisters.contains("killer"));
        assertFalse(assisters.contains("old"));
    }
}
