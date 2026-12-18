package com.frontline.game;

import com.frontline.map.StandoffMap;

/** Absolute geometry of a Standoff arena (map coordinates + origin). Pure numbers. */
public record StandoffLayout(StandoffMap map, int x0, int standY, int z0) {
    public int floorY() {
        return standY - 1;
    }

    public double absX(double relX) {
        return x0 + relX + 0.5;
    }

    public double absZ(double relZ) {
        return z0 + relZ + 0.5;
    }

    /** Yaw that makes a unit at the given home face the arena centre. */
    public float yawTowardCentre(StandoffMap.Spot home) {
        double dx = -home.x();
        double dz = -home.z();
        return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
    }
}
