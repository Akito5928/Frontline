package com.frontline.mode.battleroyale;

import java.util.List;
import java.util.Random;

/** Weighted loot roll. Item ids are plain strings supplied by data (never hardcoded here). */
public final class LootTable {
    public record Entry(String itemId, int weight, int minCount, int maxCount) {
        public Entry {
            if (weight <= 0 || minCount < 1 || maxCount < minCount) {
                throw new IllegalArgumentException("invalid loot entry");
            }
        }
    }

    public record Drop(String itemId, int count) {}

    private final List<Entry> entries;
    private final int totalWeight;

    public LootTable(List<Entry> entries) {
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("loot table is empty");
        }
        this.entries = List.copyOf(entries);
        this.totalWeight = entries.stream().mapToInt(Entry::weight).sum();
    }

    public Drop roll(Random random) {
        int r = random.nextInt(totalWeight);
        for (Entry e : entries) {
            r -= e.weight();
            if (r < 0) {
                int count = e.minCount() + random.nextInt(e.maxCount() - e.minCount() + 1);
                return new Drop(e.itemId(), count);
            }
        }
        throw new IllegalStateException("unreachable");
    }
}
