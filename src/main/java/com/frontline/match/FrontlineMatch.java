package com.frontline.match;

import com.frontline.objective.CapturePoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Frontline rules (Vertical Slice): attackers capture the objectives in order. Capturing the last
 * one wins. Each capture restores tickets. Tickets hitting 0 or time running out means defenders win.
 * Pure logic - Minecraft glue calls {@link #tick(int, int)} and {@link #onAttackerDeath()} on the server.
 */
public final class FrontlineMatch {
    private final FrontlineConfig config;
    private final MatchStateMachine stateMachine = new MatchStateMachine();
    private final TicketManager tickets;
    private final List<CapturePoint> objectives = new ArrayList<>();
    private int activeIndex;
    private int elapsedTicks;
    private MatchResult result;

    public FrontlineMatch(FrontlineConfig config, List<String> objectiveIds) {
        if (objectiveIds == null || objectiveIds.isEmpty()) {
            throw new IllegalArgumentException("at least one objective is required");
        }
        this.config = config;
        this.tickets = new TicketManager(config.initialTickets(), config.maxTickets());
        for (String id : objectiveIds) {
            objectives.add(new CapturePoint(id, config));
        }
    }

    public MatchState state() {
        return stateMachine.current();
    }

    public void advance(MatchState to) {
        stateMachine.transition(to);
    }

    public int tickets() {
        return tickets.tickets();
    }

    public int elapsedTicks() {
        return elapsedTicks;
    }

    public int remainingTicks() {
        return Math.max(0, config.matchDurationTicks() - elapsedTicks);
    }

    public List<CapturePoint> objectives() {
        return Collections.unmodifiableList(objectives);
    }

    /** The objective attackers currently have to take, or null when all are captured. */
    public CapturePoint activeObjective() {
        return activeIndex < objectives.size() ? objectives.get(activeIndex) : null;
    }

    public MatchResult result() {
        return result;
    }

    /** Call once per server tick while ACTIVE with the player counts inside the active objective. */
    public void tick(int attackersInside, int defendersInside) {
        if (state() != MatchState.ACTIVE) {
            return;
        }
        elapsedTicks++;

        CapturePoint active = activeObjective();
        if (active != null && active.tick(attackersInside, defendersInside) == CapturePoint.Event.CAPTURED) {
            activeIndex++;
            if (activeIndex >= objectives.size()) {
                finish(MatchResult.Outcome.ATTACKERS_WIN, MatchResult.Reason.HQ_CAPTURED);
                return;
            }
            tickets.restore(config.ticketRestoreOnSector());
        }

        if (elapsedTicks >= config.matchDurationTicks()) {
            finish(MatchResult.Outcome.DEFENDERS_WIN, MatchResult.Reason.TIME_EXPIRED);
        }
    }

    /** Call when an attacker's death is confirmed (ticket is spent on confirmed death). */
    public void onAttackerDeath() {
        if (state() != MatchState.ACTIVE) {
            return;
        }
        tickets.consume(config.ticketsPerAttackerDeath());
        if (tickets.isDepleted()) {
            finish(MatchResult.Outcome.DEFENDERS_WIN, MatchResult.Reason.TICKETS_DEPLETED);
        }
    }

    private void finish(MatchResult.Outcome outcome, MatchResult.Reason reason) {
        result = new MatchResult(outcome, reason);
        stateMachine.transition(MatchState.RESULTS);
    }
}
