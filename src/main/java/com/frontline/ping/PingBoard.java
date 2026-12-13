package com.frontline.ping;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Team pings with a per-player cooldown, one active ping per player and a lifetime. Server-side rules. */
public final class PingBoard {
    public record Ping(String owner, int team, PingType type, double x, double y, double z, long createdTick) {}

    private final int cooldownTicks;
    private final int lifetimeTicks;
    private final Map<String, Ping> byOwner = new HashMap<>();
    private final Map<String, Long> lastPing = new HashMap<>();

    public PingBoard(int cooldownTicks, int lifetimeTicks) {
        this.cooldownTicks = cooldownTicks;
        this.lifetimeTicks = lifetimeTicks;
    }

    public static PingBoard defaults() {
        return new PingBoard(10, 10 * 20);
    }

    /** Returns false when the player pings too fast (the request is ignored). */
    public boolean add(String owner, int team, PingType type, double x, double y, double z, long nowTick) {
        Long last = lastPing.get(owner);
        if (last != null && nowTick - last < cooldownTicks) {
            return false;
        }
        lastPing.put(owner, nowTick);
        byOwner.put(owner, new Ping(owner, team, type, x, y, z, nowTick));
        return true;
    }

    public List<Ping> active(int team, long nowTick) {
        List<Ping> result = new ArrayList<>();
        Iterator<Ping> it = byOwner.values().iterator();
        while (it.hasNext()) {
            Ping p = it.next();
            if (nowTick - p.createdTick() >= lifetimeTicks) {
                it.remove();
            } else if (p.team() == team) {
                result.add(p);
            }
        }
        return result;
    }
}
