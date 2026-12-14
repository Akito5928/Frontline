package com.frontline;

import com.frontline.match.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FrontlineMatchTest {
    private static final List<List<String>> SECTORS = List.of(List.of("1A", "1B"), List.of("2A", "2B"), List.of("HQ"));

    private FrontlineMatch active(FrontlineConfig cfg) {
        FrontlineMatch m = new FrontlineMatch(cfg, SECTORS);
        m.advance(MatchState.SETUP);
        m.advance(MatchState.WAITING);
        m.advance(MatchState.BRIEFING);
        m.advance(MatchState.DEPLOYING);
        m.advance(MatchState.ACTIVE);
        return m;
    }

    private List<int[]> attackersOnAll(FrontlineMatch m) {
        List<int[]> c = new ArrayList<>();
        for (int i = 0; i < m.activeObjectives().size(); i++) c.add(new int[]{1, 0});
        return c;
    }

    private void clearSector(FrontlineMatch m) {
        int sector = m.activeSector();
        int guard = 0;
        while (m.state() == MatchState.ACTIVE && m.activeSector() == sector && guard++ < 100_000) {
            m.tick(attackersOnAll(m));
        }
    }

    @Test
    void attackersWinByClearingAllSectors() {
        FrontlineMatch m = active(FrontlineConfig.defaults());
        assertEquals(0, m.activeSector());
        clearSector(m);
        assertEquals(1, m.activeSector());
        clearSector(m);
        assertEquals(2, m.activeSector());
        clearSector(m);
        assertEquals(MatchState.RESULTS, m.state());
        assertEquals(MatchResult.Outcome.ATTACKERS_WIN, m.result().outcome());
        assertEquals(MatchResult.Reason.HQ_CAPTURED, m.result().reason());
    }

    @Test
    void sectorNeedsEveryObjectiveCaptured() {
        FrontlineConfig cfg = FrontlineConfig.defaults().withCaptureDurationTicks(10);
        FrontlineMatch m = active(cfg);
        for (int i = 0; i < 50; i++) {
            m.tick(List.of(new int[]{1, 0}, new int[]{0, 1}));   // second point is held by defenders
        }
        assertEquals(0, m.activeSector());
        assertTrue(m.activeObjectives().get(0).isCaptured());
        assertFalse(m.activeObjectives().get(1).isCaptured());
        for (int i = 0; i < 20; i++) {
            m.tick(List.of(new int[]{0, 0}, new int[]{1, 0}));
        }
        assertEquals(1, m.activeSector());
    }

    @Test
    void sectorClearRestoresTicketsUpToCap() {
        FrontlineMatch m = active(FrontlineConfig.defaults().withInitialTickets(200));
        clearSector(m);
        assertEquals(250, m.tickets());
        clearSector(m);
        assertEquals(300, m.tickets());
    }

    @Test
    void ticketsDepletedMeansDefendersWin() {
        FrontlineMatch m = active(FrontlineConfig.defaults().withInitialTickets(2));
        m.onAttackerDeath();
        assertEquals(MatchState.ACTIVE, m.state());
        m.onAttackerDeath();
        assertEquals(MatchState.RESULTS, m.state());
        assertEquals(MatchResult.Reason.TICKETS_DEPLETED, m.result().reason());
    }

    @Test
    void timeExpiredMeansDefendersWin() {
        FrontlineMatch m = active(FrontlineConfig.defaults().withMatchDurationTicks(100));
        for (int i = 0; i < 100; i++) m.tick(List.of(new int[]{0, 1}, new int[]{0, 1}));
        assertEquals(MatchState.RESULTS, m.state());
        assertEquals(MatchResult.Reason.TIME_EXPIRED, m.result().reason());
    }

    @Test
    void finalCaptureBeatsTimeLimitOnSameTick() {
        FrontlineConfig cfg = FrontlineConfig.defaults().withCaptureDurationTicks(10).withMatchDurationTicks(30);
        FrontlineMatch m = new FrontlineMatch(cfg, List.of(List.of("A"), List.of("B"), List.of("C")));
        m.advance(MatchState.SETUP); m.advance(MatchState.WAITING); m.advance(MatchState.BRIEFING);
        m.advance(MatchState.DEPLOYING); m.advance(MatchState.ACTIVE);
        for (int i = 0; i < 30; i++) m.tick(List.of(new int[]{1, 0}));
        assertEquals(MatchResult.Outcome.ATTACKERS_WIN, m.result().outcome());
    }

    @Test
    void nothingHappensOutsideActive() {
        FrontlineMatch m = new FrontlineMatch(FrontlineConfig.defaults(), List.of(List.of("A")));
        m.tick(List.of(new int[]{1, 0}));
        m.onAttackerDeath();
        assertEquals(300, m.tickets());
        assertEquals(0, m.elapsedTicks());
    }
}
