package com.frontline.player;

/**
 * Life cycle of one combatant (human or BOT): ALIVE -> (DOWNED) -> DEAD -> RESPAWNING -> ALIVE.
 * DOWNED is part of the model so Medic revive can be added later without reshaping this class.
 */
public final class PlayerLife {
    private LifeState state = LifeState.ALIVE;
    private int respawnRemainingTicks;
    private int protectionRemainingTicks;

    public LifeState state() {
        return state;
    }

    public int respawnRemainingTicks() {
        return respawnRemainingTicks;
    }

    public boolean isProtected() {
        return state == LifeState.ALIVE && protectionRemainingTicks > 0;
    }

    public void down() {
        require(state == LifeState.ALIVE, "down() requires ALIVE");
        state = LifeState.DOWNED;
    }

    public void revive() {
        require(state == LifeState.DOWNED, "revive() requires DOWNED");
        state = LifeState.ALIVE;
    }

    /** Confirmed death. The caller decides when tickets are spent. */
    public void die(int respawnDelayTicks) {
        require(state == LifeState.ALIVE || state == LifeState.DOWNED, "die() requires ALIVE or DOWNED");
        state = LifeState.DEAD;
        respawnRemainingTicks = respawnDelayTicks;
        protectionRemainingTicks = 0;
    }

    public void tick() {
        if (state == LifeState.DEAD) {
            if (respawnRemainingTicks > 0) {
                respawnRemainingTicks--;
            }
            if (respawnRemainingTicks == 0) {
                state = LifeState.RESPAWNING;
            }
        } else if (state == LifeState.ALIVE && protectionRemainingTicks > 0) {
            protectionRemainingTicks--;
        }
    }

    public void respawn(int protectionTicks) {
        require(state == LifeState.RESPAWNING, "respawn() requires RESPAWNING");
        state = LifeState.ALIVE;
        protectionRemainingTicks = protectionTicks;
    }

    /** Firing a weapon or taking damage ends spawn protection. */
    public void onFiredOrDamaged() {
        protectionRemainingTicks = 0;
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new IllegalStateException(message);
        }
    }
}
