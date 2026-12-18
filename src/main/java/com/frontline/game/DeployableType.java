package com.frontline.game;

import java.util.Optional;

/** Server-managed placeable gear (MASTER_SPEC 7.1). No free building: limited counts, limited lifetime, removed after the match. */
public enum DeployableType {
    SANDBAGS("sandbags", 2, 20 * 180, 0),
    BARRICADE("barricade", 2, 20 * 180, 0),
    AMMO_BOX("ammo_box", 2, 20 * 120, 6),
    MED_STATION("med_station", 2, 20 * 45, 0);

    public static final int MAX_PER_TEAM = 16;

    private final String key;
    private final int maxPerOwner;
    private final int lifetimeTicks;
    private final int charges;

    DeployableType(String key, int maxPerOwner, int lifetimeTicks, int charges) {
        this.key = key;
        this.maxPerOwner = maxPerOwner;
        this.lifetimeTicks = lifetimeTicks;
        this.charges = charges;
    }

    public String key() { return key; }
    public int maxPerOwner() { return maxPerOwner; }
    public int lifetimeTicks() { return lifetimeTicks; }
    public int charges() { return charges; }

    public static Optional<DeployableType> byKey(String key) {
        for (DeployableType t : values()) {
            if (t.key.equals(key)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    /** Whether one more of this type may be placed, given what the owner and the team already have. */
    public static boolean canPlace(DeployableType type, int ownerCount, int teamCount) {
        return ownerCount < type.maxPerOwner && teamCount < MAX_PER_TEAM;
    }
}
