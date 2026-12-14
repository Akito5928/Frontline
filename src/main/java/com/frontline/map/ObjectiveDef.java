package com.frontline.map;

/** An objective position relative to the arena origin, belonging to a sector (0-based). */
public record ObjectiveDef(String id, int sector, double x, double z) {
}
