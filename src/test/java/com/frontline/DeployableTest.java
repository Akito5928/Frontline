package com.frontline;

import com.frontline.game.DeployableType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeployableTest {
    @Test
    void limitsAndLookup() {
        assertEquals(DeployableType.AMMO_BOX, DeployableType.byKey("ammo_box").get());
        assertTrue(DeployableType.byKey("nuke").isEmpty());
        assertTrue(DeployableType.canPlace(DeployableType.SANDBAGS, 1, 5));
        assertFalse(DeployableType.canPlace(DeployableType.SANDBAGS, 2, 5));
        assertFalse(DeployableType.canPlace(DeployableType.SANDBAGS, 0, DeployableType.MAX_PER_TEAM));
        assertTrue(DeployableType.AMMO_BOX.charges() > 0);
    }
}
