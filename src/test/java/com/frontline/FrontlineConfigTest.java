package com.frontline;

import com.frontline.match.FrontlineConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FrontlineConfigTest {
    @Test
    void defaultsMatchSpec() {
        FrontlineConfig c = FrontlineConfig.defaults();
        assertEquals(300, c.initialTickets());
        assertEquals(50, c.ticketRestoreOnSector());
        assertEquals(160, c.respawnDelayTicks());
        assertEquals(40, c.spawnProtectionTicks());
        assertEquals(600, c.captureDurationTicks());
        assertEquals(8.0, c.captureRadius(), 1e-9);
        assertEquals(12.0, c.spawnDangerRadius(), 1e-9);
    }

    @Test
    void invalidValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> FrontlineConfig.defaults().withInitialTickets(0));
        assertThrows(IllegalArgumentException.class, () -> FrontlineConfig.defaults().withInitialTickets(301));
    }
}
