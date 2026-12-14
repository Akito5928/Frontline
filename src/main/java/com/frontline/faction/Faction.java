package com.frontline.faction;

/** A cosmetic faction (MASTER_SPEC 3.2): names and colours only, never stats. Colour is 0xRRGGBB. */
public record Faction(String id, String name, String tagline, int color) {
    public Faction {
        if (id == null || id.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("faction needs an id and a name");
        }
        if (color < 0 || color > 0xFFFFFF) {
            throw new IllegalArgumentException("faction colour must be 0xRRGGBB");
        }
    }
}
