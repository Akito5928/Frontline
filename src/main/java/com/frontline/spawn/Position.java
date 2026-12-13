package com.frontline.spawn;

public record Position(double x, double y, double z) {
    public double distanceTo(Position o) {
        double dx = x - o.x;
        double dy = y - o.y;
        double dz = z - o.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
