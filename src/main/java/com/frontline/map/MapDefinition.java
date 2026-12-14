package com.frontline.map;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Data-driven map description (all coordinates relative to the arena origin; +X is the attack direction). */
public record MapDefinition(String id, double minX, double maxX, double minZ, double maxZ,
                            double attackerSpawnX, List<ObjectiveDef> objectives) {

    public MapDefinition {
        if (maxX <= minX || maxZ <= minZ) {
            throw new IllegalArgumentException("invalid map bounds");
        }
        if (objectives == null || objectives.isEmpty()) {
            throw new IllegalArgumentException("map needs at least one objective");
        }
        if (attackerSpawnX < minX || attackerSpawnX > maxX) {
            throw new IllegalArgumentException("attacker spawn outside bounds");
        }
        Set<String> ids = new HashSet<>();
        int maxSector = -1;
        for (ObjectiveDef o : objectives) {
            if (!ids.add(o.id())) {
                throw new IllegalArgumentException("duplicate objective id " + o.id());
            }
            if (o.sector() < 0) {
                throw new IllegalArgumentException("negative sector for " + o.id());
            }
            if (o.x() < minX || o.x() > maxX || o.z() < minZ || o.z() > maxZ) {
                throw new IllegalArgumentException("objective outside bounds: " + o.id());
            }
            maxSector = Math.max(maxSector, o.sector());
        }
        for (int s = 0; s <= maxSector; s++) {
            boolean found = false;
            for (ObjectiveDef o : objectives) {
                if (o.sector() == s) {
                    found = true;
                }
            }
            if (!found) {
                throw new IllegalArgumentException("sector " + s + " has no objective");
            }
        }
        objectives = List.copyOf(objectives);
    }

    public int sectorCount() {
        int max = 0;
        for (ObjectiveDef o : objectives) {
            max = Math.max(max, o.sector());
        }
        return max + 1;
    }

    public List<ObjectiveDef> objectivesIn(int sector) {
        List<ObjectiveDef> r = new ArrayList<>();
        for (ObjectiveDef o : objectives) {
            if (o.sector() == sector) {
                r.add(o);
            }
        }
        return r;
    }
}
