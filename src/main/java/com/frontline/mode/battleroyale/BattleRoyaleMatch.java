package com.frontline.mode.battleroyale;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Battle Royale rules: Solo (no down), Duo/Squad (down, revive, bleed out). A team is eliminated when it
 * has no ALIVE member. Placement is decided as teams are eliminated; the last team standing wins.
 */
public final class BattleRoyaleMatch {
    public enum Mode { SOLO, DUO, SQUAD }

    public enum MemberState { ALIVE, DOWNED, ELIMINATED }

    private final Mode mode;
    private final Map<String, List<String>> teams = new LinkedHashMap<>();
    private final Map<String, String> teamOf = new HashMap<>();
    private final Map<String, MemberState> state = new HashMap<>();
    private final Map<String, Integer> placement = new HashMap<>();
    private int teamsAlive;
    private String winner;
    private boolean finished;

    public BattleRoyaleMatch(Mode mode, Map<String, List<String>> teamMembers) {
        if (teamMembers.size() < 2) {
            throw new IllegalArgumentException("at least two teams are required");
        }
        int maxSize = switch (mode) { case SOLO -> 1; case DUO -> 2; case SQUAD -> 4; };
        this.mode = mode;
        for (Map.Entry<String, List<String>> e : teamMembers.entrySet()) {
            if (e.getValue().isEmpty() || e.getValue().size() > maxSize) {
                throw new IllegalArgumentException("invalid team size for " + mode + ": " + e.getKey());
            }
            teams.put(e.getKey(), List.copyOf(e.getValue()));
            for (String m : e.getValue()) {
                if (teamOf.put(m, e.getKey()) != null) {
                    throw new IllegalArgumentException("duplicate member " + m);
                }
                state.put(m, MemberState.ALIVE);
            }
        }
        this.teamsAlive = teams.size();
    }

    /** A member took lethal damage. */
    public void onLethalDamage(String victim) {
        MemberState s = state.get(victim);
        if (finished || s == null || s == MemberState.ELIMINATED) {
            return;
        }
        if (s == MemberState.DOWNED) {
            eliminate(victim);               // finished off while downed
            return;
        }
        if (mode == Mode.SOLO || !hasOtherAlive(victim)) {
            eliminate(victim);
            return;
        }
        state.put(victim, MemberState.DOWNED);
    }

    /** Eliminates a member outright (used for BOTs, which never go down). */
    public void forceEliminate(String member) {
        MemberState s = state.get(member);
        if (!finished && s != null && s != MemberState.ELIMINATED) {
            eliminate(member);
        }
    }

    public boolean revive(String member) {
        if (finished || state.get(member) != MemberState.DOWNED) {
            return false;
        }
        state.put(member, MemberState.ALIVE);
        return true;
    }

    public void bleedOut(String member) {
        if (state.get(member) == MemberState.DOWNED) {
            eliminate(member);
        }
    }

    private boolean hasOtherAlive(String member) {
        for (String m : teams.get(teamOf.get(member))) {
            if (!m.equals(member) && state.get(m) == MemberState.ALIVE) {
                return true;
            }
        }
        return false;
    }

    private void eliminate(String member) {
        state.put(member, MemberState.ELIMINATED);
        String team = teamOf.get(member);
        boolean anyAlive = false;
        for (String m : teams.get(team)) {
            if (state.get(m) == MemberState.ALIVE) {
                anyAlive = true;
            }
        }
        if (anyAlive || placement.containsKey(team)) {
            return;
        }
        // Team wiped: remaining downed members go down with it.
        for (String m : teams.get(team)) {
            state.put(m, MemberState.ELIMINATED);
        }
        placement.put(team, teamsAlive);
        teamsAlive--;
        if (teamsAlive == 1) {
            for (String t : teams.keySet()) {
                if (!placement.containsKey(t)) {
                    winner = t;
                    placement.put(t, 1);
                }
            }
            finished = true;
        } else if (teamsAlive == 0) {
            finished = true;
        }
    }

    public MemberState stateOf(String member) { return state.get(member); }
    public boolean isFinished() { return finished; }
    public String winner() { return winner; }
    public int teamsAlive() { return teamsAlive; }

    /** 1 = winner; null while the team is still alive. */
    public Integer placementOf(String team) { return placement.get(team); }

    public List<String> aliveTeams() {
        List<String> r = new ArrayList<>();
        for (String t : teams.keySet()) {
            if (!placement.containsKey(t)) {
                r.add(t);
            }
        }
        return r;
    }
}
