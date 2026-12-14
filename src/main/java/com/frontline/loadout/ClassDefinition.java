package com.frontline.loadout;

import java.util.List;

/** One playable class. Weapon ids are plain strings ("namespace:path") loaded from data, never hardcoded in logic. */
public record ClassDefinition(String id, List<String> primaries, String secondary, int armor, int medkits) {
    public ClassDefinition(String id, List<String> primaries, String secondary) {
        this(id, primaries, secondary, 50, 2);
    }
}
