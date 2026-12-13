package com.frontline;

import com.frontline.player.LifeState;
import com.frontline.player.PlayerLife;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerLifeTest {
    @Test
    void deathRespawnAndProtection() {
        PlayerLife p = new PlayerLife();
        p.die(160);
        assertEquals(LifeState.DEAD, p.state());
        for (int i = 0; i < 159; i++) p.tick();
        assertEquals(LifeState.DEAD, p.state());
        p.tick();
        assertEquals(LifeState.RESPAWNING, p.state());
        p.respawn(40);
        assertEquals(LifeState.ALIVE, p.state());
        assertTrue(p.isProtected());
        for (int i = 0; i < 40; i++) p.tick();
        assertFalse(p.isProtected());
    }

    @Test
    void firingEndsProtection() {
        PlayerLife p = new PlayerLife();
        p.die(0);
        p.tick();
        p.respawn(40);
        assertTrue(p.isProtected());
        p.onFiredOrDamaged();
        assertFalse(p.isProtected());
    }

    @Test
    void illegalTransitionsAreRejected() {
        PlayerLife p = new PlayerLife();
        assertThrows(IllegalStateException.class, () -> p.respawn(40));
        assertThrows(IllegalStateException.class, p::revive);
        p.down();
        p.revive();
        assertEquals(LifeState.ALIVE, p.state());
    }
}
