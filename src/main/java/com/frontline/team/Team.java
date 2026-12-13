package com.frontline.team;

/** Frontline sides. Pure logic enum (no Minecraft dependency). */
public enum Team {
    ATTACKERS,
    DEFENDERS;

    public Team opposite() {
        return this == ATTACKERS ? DEFENDERS : ATTACKERS;
    }
}
