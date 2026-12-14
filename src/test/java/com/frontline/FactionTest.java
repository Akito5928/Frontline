package com.frontline;

import com.frontline.faction.Faction;
import com.frontline.faction.FactionPicker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FactionTest {
    @Test
    void enemyIsAlwaysADifferentFaction() {
        for (int n = 2; n <= 6; n++) {
            for (int i = -3; i < 12; i++) {
                int own = FactionPicker.normalize(i, n);
                assertTrue(own >= 0 && own < n);
                assertTrue(FactionPicker.enemyOf(i, n) != own);
            }
        }
        assertEquals(0, FactionPicker.enemyOf(5, 1));
        assertEquals(0, FactionPicker.normalize(5, 0));
    }

    @Test
    void factionValidation() {
        assertEquals("X", new Faction("x", "X", "t", 0xFF8C00).name());
        assertThrows(IllegalArgumentException.class, () -> new Faction("", "X", "", 0));
        assertThrows(IllegalArgumentException.class, () -> new Faction("x", "X", "", -1));
        assertThrows(IllegalArgumentException.class, () -> new Faction("x", "X", "", 0x1000000));
    }
}
