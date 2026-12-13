package com.frontline.score;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ScoreTable {
    private final Map<String, Integer> totals = new HashMap<>();

    public void add(String playerId, ScoreEvent event) {
        totals.merge(playerId, event.points(), Integer::sum);
    }

    public int total(String playerId) {
        return totals.getOrDefault(playerId, 0);
    }

    /** Player ids sorted by score, highest first (ties by id for a stable order). */
    public List<String> leaderboard() {
        List<String> ids = new ArrayList<>(totals.keySet());
        ids.sort((a, b) -> {
            int c = Integer.compare(total(b), total(a));
            return c != 0 ? c : a.compareTo(b);
        });
        return ids;
    }
}
