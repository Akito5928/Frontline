package com.frontline;

import com.frontline.match.MatchState;
import com.frontline.match.MatchStateMachine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MatchStateMachineTest {
    @Test
    void fullLifecycleIsAllowed() {
        MatchStateMachine sm = new MatchStateMachine();
        MatchState[] path = {MatchState.SETUP, MatchState.WAITING, MatchState.BRIEFING, MatchState.DEPLOYING,
                MatchState.ACTIVE, MatchState.RESULTS, MatchState.CLEANUP, MatchState.IDLE};
        for (MatchState s : path) {
            sm.transition(s);
            assertEquals(s, sm.current());
        }
    }

    @Test
    void illegalTransitionIsRejected() {
        MatchStateMachine sm = new MatchStateMachine();
        assertThrows(IllegalStateException.class, () -> sm.transition(MatchState.ACTIVE));
        assertEquals(MatchState.IDLE, sm.current());
    }

    @Test
    void abortGoesToCleanup() {
        MatchStateMachine sm = new MatchStateMachine();
        sm.transition(MatchState.SETUP);
        sm.transition(MatchState.CLEANUP);
        assertEquals(MatchState.CLEANUP, sm.current());
        assertFalse(sm.canTransition(MatchState.ACTIVE));
    }
}
