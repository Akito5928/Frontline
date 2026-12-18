package com.frontline.mode.battleroyale;

import java.util.List;
import java.util.Random;

/** Server-authoritative shrinking safe zone with the next zone known in advance. */
public final class SafeZone {
    public enum Stage { WAITING, SHRINKING, DONE }

    private final List<ZonePhase> phases;
    private final Random random;
    private double cx;
    private double cz;
    private double radius;
    private double fromCx;
    private double fromCz;
    private double fromRadius;
    private double nextCx;
    private double nextCz;
    private double nextRadius;
    private int phaseIndex;
    private int stageTicks;
    private Stage stage = Stage.WAITING;

    public SafeZone(double cx, double cz, double radius, List<ZonePhase> phases, long seed) {
        if (phases.isEmpty() || radius <= 0) {
            throw new IllegalArgumentException("invalid zone setup");
        }
        double prev = radius;
        for (ZonePhase p : phases) {
            if (p.endRadius() >= prev) {
                throw new IllegalArgumentException("zone must shrink every phase");
            }
            prev = p.endRadius();
        }
        this.phases = List.copyOf(phases);
        this.random = new Random(seed);
        this.cx = cx;
        this.cz = cz;
        this.radius = radius;
        planNext();
    }

    private void planNext() {
        ZonePhase p = phases.get(phaseIndex);
        nextRadius = p.endRadius();
        double maxOffset = radius - nextRadius;          // the next circle always fits inside the current one
        double angle = random.nextDouble() * Math.PI * 2.0;
        double dist = random.nextDouble() * maxOffset;
        nextCx = cx + Math.cos(angle) * dist;
        nextCz = cz + Math.sin(angle) * dist;
    }

    public void tick() {
        if (stage == Stage.DONE) {
            return;
        }
        ZonePhase p = phases.get(phaseIndex);
        stageTicks++;
        if (stage == Stage.WAITING) {
            if (stageTicks >= p.waitTicks()) {
                stage = Stage.SHRINKING;
                stageTicks = 0;
                fromCx = cx;
                fromCz = cz;
                fromRadius = radius;
            }
        } else {
            double t = Math.min(1.0, stageTicks / (double) p.shrinkTicks());
            cx = fromCx + (nextCx - fromCx) * t;
            cz = fromCz + (nextCz - fromCz) * t;
            radius = fromRadius + (nextRadius - fromRadius) * t;
            if (t >= 1.0) {
                phaseIndex++;
                stageTicks = 0;
                if (phaseIndex >= phases.size()) {
                    stage = Stage.DONE;
                } else {
                    stage = Stage.WAITING;
                    planNext();
                }
            }
        }
    }

    public boolean isOutside(double x, double z) {
        double dx = x - cx;
        double dz = z - cz;
        return dx * dx + dz * dz > radius * radius;
    }

    /** Damage per tick for a player outside the zone (uses the last phase once the zone has finished). */
    public double damagePerTick() {
        int i = Math.min(phaseIndex, phases.size() - 1);
        return phases.get(i).damagePerSecond() / 20.0;
    }

    public Stage stage() { return stage; }

    /** Ticks left in the current stage (waiting before the shrink, or shrinking). 0 when the zone is final. */
    public int stageTicksRemaining() {
        if (stage == Stage.DONE) {
            return 0;
        }
        ZonePhase p = phases.get(Math.min(phaseIndex, phases.size() - 1));
        int total = stage == Stage.WAITING ? p.waitTicks() : p.shrinkTicks();
        return Math.max(0, total - stageTicks);
    }
    public double centerX() { return cx; }
    public double centerZ() { return cz; }
    public double radius() { return radius; }
    public double nextCenterX() { return nextCx; }
    public double nextCenterZ() { return nextCz; }
    public double nextRadius() { return nextRadius; }
    public int phaseIndex() { return phaseIndex; }
}
