package com.frontline;

import com.frontline.match.FrontlineConfig;
import com.frontline.objective.CapturePoint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CapturePointTest {
    private final FrontlineConfig cfg = FrontlineConfig.defaults();

    @Test
    void singleAttackerCapturesInThirtySeconds() {
        CapturePoint p = new CapturePoint("A", cfg);
        int ticks = 0;
        CapturePoint.Event e = CapturePoint.Event.NONE;
        while (e != CapturePoint.Event.CAPTURED && ticks < 10_000) {
            e = p.tick(1, 0);
            ticks++;
        }
        assertEquals(600, ticks);
        assertTrue(p.isCaptured());
    }

    @Test
    void moreAttackersCaptureFasterButCapped() {
        CapturePoint two = new CapturePoint("A", cfg);
        int t2 = 0;
        while (!two.isCaptured()) { two.tick(2, 0); t2++; }
        CapturePoint many = new CapturePoint("B", cfg);
        int tMany = 0;
        while (!many.isCaptured()) { many.tick(10, 0); tMany++; }
        assertTrue(t2 < 600);
        assertEquals(300, tMany); // capped at 2.0x
    }

    @Test
    void contestedFreezesProgress() {
        CapturePoint p = new CapturePoint("A", cfg);
        for (int i = 0; i < 100; i++) p.tick(1, 0);
        double before = p.progress();
        p.tick(1, 1);
        assertEquals(CapturePoint.State.CONTESTED, p.state());
        assertEquals(before, p.progress(), 1e-9);
    }

    @Test
    void emptyPointFreezesThenDecays() {
        CapturePoint p = new CapturePoint("A", cfg);
        for (int i = 0; i < 100; i++) p.tick(1, 0);
        double before = p.progress();
        for (int i = 0; i < cfg.emptyDecayDelayTicks(); i++) p.tick(0, 0);
        assertEquals(before, p.progress(), 1e-9);
        for (int i = 0; i < 20; i++) p.tick(0, 0);
        assertTrue(p.progress() < before);
    }

    @Test
    void defendersPushProgressBackToNeutral() {
        CapturePoint p = new CapturePoint("A", cfg);
        for (int i = 0; i < 100; i++) p.tick(1, 0);
        for (int i = 0; i < 1000; i++) p.tick(0, 1);
        assertEquals(0.0, p.progress(), 1e-9);
        assertEquals(CapturePoint.State.NEUTRAL, p.state());
    }
}
