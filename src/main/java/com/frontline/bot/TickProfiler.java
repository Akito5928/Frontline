package com.frontline.bot;

import java.util.HashMap;
import java.util.Map;

/** Collects time spent per AI category so scheduling values can be tuned from measurements. */
public final class TickProfiler {
    private final Map<String, long[]> stats = new HashMap<>(); // [totalNanos, count]

    public void record(String category, long nanos) {
        long[] s = stats.computeIfAbsent(category, k -> new long[2]);
        s[0] += nanos;
        s[1]++;
    }

    public double averageMillis(String category) {
        long[] s = stats.get(category);
        return s == null || s[1] == 0 ? 0.0 : s[0] / (double) s[1] / 1_000_000.0;
    }

    public long samples(String category) {
        long[] s = stats.get(category);
        return s == null ? 0 : s[1];
    }

    public void reset() {
        stats.clear();
    }
}
