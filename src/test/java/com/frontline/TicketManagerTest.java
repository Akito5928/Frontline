package com.frontline;

import com.frontline.match.TicketManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TicketManagerTest {
    @Test
    void consumeAndRestoreAreClamped() {
        TicketManager t = new TicketManager(300, 300);
        t.consume(1);
        assertEquals(299, t.tickets());
        t.restore(50);
        assertEquals(300, t.tickets());
        t.consume(1000);
        assertEquals(0, t.tickets());
        assertTrue(t.isDepleted());
    }

    @Test
    void invalidSetupIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TicketManager(301, 300));
    }
}
