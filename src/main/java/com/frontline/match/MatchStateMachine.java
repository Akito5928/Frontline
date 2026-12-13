package com.frontline.match;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Validates match lifecycle transitions (TECH_ARCH section 4). Illegal transitions are rejected. */
public final class MatchStateMachine {
    private static final Map<MatchState, Set<MatchState>> ALLOWED = new EnumMap<>(MatchState.class);

    static {
        ALLOWED.put(MatchState.IDLE, EnumSet.of(MatchState.SETUP));
        ALLOWED.put(MatchState.SETUP, EnumSet.of(MatchState.WAITING, MatchState.CLEANUP));
        ALLOWED.put(MatchState.WAITING, EnumSet.of(MatchState.BRIEFING, MatchState.CLEANUP));
        ALLOWED.put(MatchState.BRIEFING, EnumSet.of(MatchState.DEPLOYING, MatchState.CLEANUP));
        ALLOWED.put(MatchState.DEPLOYING, EnumSet.of(MatchState.ACTIVE, MatchState.CLEANUP));
        ALLOWED.put(MatchState.ACTIVE, EnumSet.of(MatchState.RESULTS, MatchState.CLEANUP));
        ALLOWED.put(MatchState.RESULTS, EnumSet.of(MatchState.CLEANUP));
        ALLOWED.put(MatchState.CLEANUP, EnumSet.of(MatchState.IDLE));
    }

    private MatchState current = MatchState.IDLE;

    public MatchState current() {
        return current;
    }

    public boolean canTransition(MatchState to) {
        return ALLOWED.get(current).contains(to);
    }

    public void transition(MatchState to) {
        if (!canTransition(to)) {
            throw new IllegalStateException("Illegal match transition " + current + " -> " + to);
        }
        current = to;
    }
}
