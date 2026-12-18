package com.frontline.map;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Data-driven Standoff arena: one home base per team (not capturable) and neutral points. Coordinates relative to the origin. */
public record StandoffMap(String id, double minX, double maxX, double minZ, double maxZ,
                          List<Spot> homes, List<Spot> points) {

    public record Spot(String id, double x, double z) {}

    public StandoffMap {
        if (maxX <= minX || maxZ <= minZ) {
            throw new IllegalArgumentException("invalid map bounds");
        }
        if (homes == null || homes.size() < 2) {
            throw new IllegalArgumentException("Standoff needs at least two home bases");
        }
        if (points == null || points.isEmpty()) {
            throw new IllegalArgumentException("Standoff needs at least one neutral point");
        }
        Set<String> ids = new HashSet<>();
        for (Spot s : homes) {
            check(s, minX, maxX, minZ, maxZ, ids);
        }
        for (Spot s : points) {
            check(s, minX, maxX, minZ, maxZ, ids);
        }
        homes = List.copyOf(homes);
        points = List.copyOf(points);
    }

    private static void check(Spot s, double minX, double maxX, double minZ, double maxZ, Set<String> ids) {
        if (!ids.add(s.id())) {
            throw new IllegalArgumentException("duplicate id " + s.id());
        }
        if (s.x() < minX || s.x() > maxX || s.z() < minZ || s.z() > maxZ) {
            throw new IllegalArgumentException("outside bounds: " + s.id());
        }
    }

    public int maxTeams() {
        return homes.size();
    }
}
