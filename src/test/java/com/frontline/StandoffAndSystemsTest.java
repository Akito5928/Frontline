package com.frontline;

import com.frontline.bot.AiLod;
import com.frontline.bot.AiScheduler;
import com.frontline.bot.TickProfiler;
import com.frontline.mode.standoff.NeutralPoint;
import com.frontline.mode.standoff.StandoffMatch;
import com.frontline.persistence.CareerData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StandoffAndSystemsTest {
    @Test
    void neutralPointContestedFreezesAndSingleTeamCaptures() {
        NeutralPoint p = new NeutralPoint("X", 100);
        for (int i = 0; i < 50; i++) p.tick(new int[]{1, 0, 0});
        double before = p.progress();
        p.tick(new int[]{1, 1, 0});
        assertEquals(before, p.progress(), 1e-9);
        boolean changed = false;
        for (int i = 0; i < 60 && !changed; i++) changed = p.tick(new int[]{1, 0, 0});
        assertTrue(changed);
        assertEquals(0, p.owner());
    }

    @Test
    void takeoverResetsProgressForNewTeam() {
        NeutralPoint p = new NeutralPoint("X", 100);
        for (int i = 0; i < 100; i++) p.tick(new int[]{1, 0, 0});
        assertEquals(0, p.owner());
        for (int i = 0; i < 50; i++) p.tick(new int[]{0, 1, 0});
        assertEquals(0, p.owner());
        assertEquals(1, p.capturingTeam());
        for (int i = 0; i < 60; i++) p.tick(new int[]{0, 1, 0});
        assertEquals(1, p.owner());
    }

    private List<int[]> counts(int[]... c) { return new ArrayList<>(List.of(c)); }

    @Test
    void standoffScoresAndWinsOnTarget() {
        StandoffMatch m = new StandoffMatch(3, List.of("A", "B"), 20, 5, 100_000);
        int guard = 0;
        while (m.result() == null && guard++ < 100_000) {
            m.tick(counts(new int[]{1, 0, 0}, new int[]{1, 0, 0}));
        }
        assertEquals(0, m.result().winnerTeam());
        assertEquals(StandoffMatch.Reason.SCORE_TARGET, m.result().reason());
    }

    @Test
    void standoffTiebreakersThenDraw() {
        StandoffMatch m = new StandoffMatch(2, List.of("A"), 20, 1000, 100);
        for (int i = 0; i < 100; i++) m.tick(counts(new int[]{0, 0}));
        assertEquals(-1, m.result().winnerTeam());          // nothing happened: draw
        StandoffMatch k = new StandoffMatch(2, List.of("A"), 20, 1000, 100);
        k.onKill(1);
        for (int i = 0; i < 100; i++) k.tick(counts(new int[]{0, 0}));
        assertEquals(1, k.result().winnerTeam());            // kills break the tie
        assertEquals(StandoffMatch.Reason.TIME_EXPIRED, k.result().reason());
    }

    @Test
    void teamCountLimits() {
        assertThrows(IllegalArgumentException.class, () -> new StandoffMatch(1, List.of("A"), 20, 10, 10));
        assertThrows(IllegalArgumentException.class, () -> new StandoffMatch(6, List.of("A"), 20, 10, 10));
    }

    @Test
    void careerRoundTripAndSafeFallback() {
        CareerData d = new CareerData();
        d.recordMatch(true, 5, 2, 1);
        d.recordMatch(false, 1, 4, 0);
        CareerData r = CareerData.deserialize(d.serialize());
        assertEquals(2, r.matches);
        assertEquals(1, r.wins);
        assertEquals(6, r.kills);
        assertEquals(0, CareerData.deserialize("garbage ###").matches);
        assertEquals(0, CareerData.deserialize("version=99\nmatches=7").matches);
        assertEquals(0, CareerData.deserialize("version=1\nmatches=abc").matches);
    }

    @Test
    void lodReducesWorkAndStaggersBots() {
        assertEquals(AiLod.FULL, AiLod.classify(10, false));
        assertEquals(AiLod.FULL, AiLod.classify(100, true));
        assertEquals(AiLod.REDUCED, AiLod.classify(50, false));
        assertEquals(AiLod.MINIMAL, AiLod.classify(100, false));
        int bots = 40;
        int[] perTick = new int[40];
        int total = 0;
        for (int tick = 0; tick < 40; tick++) {
            for (int b = 0; b < bots; b++) {
                if (AiScheduler.shouldRun(b, tick, 10, AiLod.FULL)) { perTick[tick]++; total++; }
            }
        }
        assertEquals(160, total);                       // each bot runs every 10 ticks
        for (int c : perTick) assertEquals(4, c);       // evenly spread, never all at once
        int far = 0;
        for (int tick = 0; tick < 40; tick++) {
            if (AiScheduler.shouldRun(3, tick, 10, AiLod.MINIMAL)) far++;
        }
        assertEquals(1, far);                           // 4x slower
    }

    @Test
    void profilerAverages() {
        TickProfiler p = new TickProfiler();
        p.record("nav", 2_000_000);
        p.record("nav", 4_000_000);
        assertEquals(3.0, p.averageMillis("nav"), 1e-9);
        assertEquals(0.0, p.averageMillis("none"), 1e-9);
        assertEquals(2L, p.samples("nav"));
    }
}
