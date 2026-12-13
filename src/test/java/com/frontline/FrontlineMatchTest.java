package com.frontline;

import com.frontline.match.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FrontlineMatchTest {
    private FrontlineMatch active(FrontlineConfig cfg) {
        FrontlineMatch m = new FrontlineMatch(cfg, List.of("A", "B", "C"));
        m.advance(MatchState.SETUP);
        m.advance(MatchState.WAITING);
        m.advance(MatchState.BRIEFING);
        m.advance(MatchState.DEPLOYING);
        m.advance(MatchState.ACTIVE);
        return m;
    }

    private void captureActive(FrontlineMatch m) {
        String id = m.activeObjective().id();
        int guard = 0;
        while (m.state() == MatchState.ACTIVE && m.activeObjective() != null
                && m.activeObjective().id().equals(id) && guard++ < 100_000) {
            m.tick(1, 0);
        }
    }

    @Test
    void attackersWinByCapturingAllObjectivesInOrder() {
        FrontlineMatch m = active(FrontlineConfig.defaults());
        assertEquals("A", m.activeObjective().id());
        captureActive(m);
        assertEquals("B", m.activeObjective().id());
        captureActive(m);
        assertEquals("C", m.activeObjective().id());
        captureActive(m);
        assertEquals(MatchState.RESULTS, m.state());
        assertEquals(MatchResult.Outcome.ATTACKERS_WIN, m.result().outcome());
        assertEquals(MatchResult.Reason.HQ_CAPTURED, m.result().reason());
    }

    @Test
    void sectorCaptureRestoresTicketsUpToCap() {
        FrontlineMatch m = active(FrontlineConfig.defaults().withInitialTickets(200));
        captureActive(m);
        assertEquals(250, m.tickets());
        captureActive(m);
        assertEquals(300, m.tickets());
    }

    @Test
    void ticketsDepletedMeansDefendersWin() {
        FrontlineMatch m = active(FrontlineConfig.defaults().withInitialTickets(2));
        m.onAttackerDeath();
        assertEquals(MatchState.ACTIVE, m.state());
        m.onAttackerDeath();
        assertEquals(MatchState.RESULTS, m.state());
        assertEquals(MatchResult.Outcome.DEFENDERS_WIN, m.result().outcome());
        assertEquals(MatchResult.Reason.TICKETS_DEPLETED, m.result().reason());
    }

    @Test
    void timeExpiredMeansDefendersWin() {
        FrontlineMatch m = active(FrontlineConfig.defaults().withMatchDurationTicks(100));
        for (int i = 0; i < 100; i++) m.tick(0, 1);
        assertEquals(MatchState.RESULTS, m.state());
        assertEquals(MatchResult.Reason.TIME_EXPIRED, m.result().reason());
    }

    @Test
    void finalCaptureBeatsTimeLimitOnSameTick() {
        FrontlineConfig cfg = FrontlineConfig.defaults().withCaptureDurationTicks(10).withMatchDurationTicks(30);
        FrontlineMatch m = active(cfg);
        for (int i = 0; i < 30; i++) m.tick(1, 0);
        assertEquals(MatchResult.Outcome.ATTACKERS_WIN, m.result().outcome());
    }

    @Test
    void nothingHappensOutsideActive() {
        FrontlineMatch m = new FrontlineMatch(FrontlineConfig.defaults(), List.of("A"));
        m.tick(1, 0);
        m.onAttackerDeath();
        assertEquals(300, m.tickets());
        assertEquals(0, m.elapsedTicks());
    }
}
