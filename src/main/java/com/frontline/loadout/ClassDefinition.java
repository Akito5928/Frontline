package com.frontline.loadout;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One playable class. Weapon ids are plain strings ("namespace:path") loaded from data, never hardcoded in logic.
 * gadgets: name -> count (ammo_box, sandbags, barricade, med_station, binoculars, armor_plate).
 * botPool: how many of the first primaries BOTs of this class may use (e.g. BOTs avoid bolt-action rifles).
 */
public record ClassDefinition(String id, List<String> primaries, String secondary, int armor, int medkits,
                              Map<String, Integer> gadgets, int botPool) {

    public ClassDefinition {
        gadgets = Collections.unmodifiableMap(new LinkedHashMap<>(gadgets));
        botPool = Math.max(1, Math.min(botPool, Math.max(1, primaries.size())));
    }

    public ClassDefinition(String id, List<String> primaries, String secondary) {
        this(id, primaries, secondary, 50, 2, Map.of(), primaries.size());
    }

    public List<String> botPrimaries() {
        return primaries.subList(0, Math.min(botPool, primaries.size()));
    }
}
