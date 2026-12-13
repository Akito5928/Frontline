package com.frontline.score;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Who damaged whom recently, so a kill can credit assists. */
public final class AssistTracker {
    private final int windowTicks;
    private final Map<String, Map<String, Long>> damageByVictim = new HashMap<>();

    public AssistTracker(int windowTicks) {
        this.windowTicks = windowTicks;
    }

    public void recordDamage(String victim, String attacker, long tick) {
        damageByVictim.computeIfAbsent(victim, k -> new HashMap<>()).put(attacker, tick);
    }

    /** Attackers (excluding the killer) who damaged the victim within the window. Clears the victim's record. */
    public Set<String> assistersOnKill(String victim, String killer, long nowTick) {
        Set<String> result = new HashSet<>();
        Map<String, Long> hits = damageByVictim.remove(victim);
        if (hits != null) {
            for (Map.Entry<String, Long> e : hits.entrySet()) {
                if (!e.getKey().equals(killer) && nowTick - e.getValue() <= windowTicks) {
                    result.add(e.getKey());
                }
            }
        }
        return result;
    }
}
