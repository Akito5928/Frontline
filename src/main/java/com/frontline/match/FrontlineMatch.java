package com.frontline.match;

import com.frontline.objective.CapturePoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Frontline rules: attackers clear sectors in order; a sector is cleared when ALL its objectives are captured.
 * Clearing a sector restores tickets; clearing the last sector (HQ) wins. Tickets at 0 or time running out
 * means defenders win. Pure logic - Minecraft glue supplies player counts and death events.
 */
public final class FrontlineMatch {
    private final FrontlineConfig config;
    private final MatchStateMachine stateMachine = new MatchStateMachine();
    private final TicketManager tickets;
    private final List<List<CapturePoint>> sectors = new ArrayList<>();
    private int activeSector;
    private int elapsedTicks;
    private MatchResult result;

    public FrontlineMatch(FrontlineConfig config, List<List<String>> sectorObjectiveIds) {
        if (sectorObjectiveIds == null || sectorObjectiveIds.isEmpty()) {
            throw new IllegalArgumentException("at least one sector is required");
        }
        this.config = config;
        this.tickets = new TicketManager(config.initialTickets(), config.maxTickets());
        for (List<String> ids : sectorObjectiveIds) {
            if (ids.isEmpty()) {
                throw new IllegalArgumentException("a sector needs at least one objective");
            }
            List<CapturePoint> list = new ArrayList<>();
            for (String id : ids) {
                list.add(new CapturePoint(id, config));
            }
            sectors.add(list);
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

    public int sectorCount() {
        return sectors.size();
    }

    /** Index of the sector under attack; equals sectorCount() once everything is captured. */
    public int activeSector() {
        return activeSector;
    }

    public List<CapturePoint> activeObjectives() {
        return activeSector < sectors.size() ? Collections.unmodifiableList(sectors.get(activeSector)) : List.of();
    }

    public MatchResult result() {
        return result;
    }

    /**
     * Call once per server tick while ACTIVE.
     * @param countsPerActiveObjective for each active objective (same order): {attackersInside, defendersInside}
     */
    public void tick(List<int[]> countsPerActiveObjective) {
        if (state() != MatchState.ACTIVE) {
            return;
        }
        elapsedTicks++;

        List<CapturePoint> active = activeObjectives();
        boolean allCaptured = !active.isEmpty();
        for (int i = 0; i < active.size(); i++) {
            int[] c = i < countsPerActiveObjective.size() ? countsPerActiveObjective.get(i) : new int[]{0, 0};
            active.get(i).tick(c[0], c[1]);
            if (!active.get(i).isCaptured()) {
                allCaptured = false;
            }
        }
        if (allCaptured) {
            activeSector++;
            if (activeSector >= sectors.size()) {
                finish(MatchResult.Outcome.ATTACKERS_WIN, MatchResult.Reason.HQ_CAPTURED);
                return;
            }
            tickets.restore(config.ticketRestoreOnSector());
        }

        if (elapsedTicks >= config.matchDurationTicks()) {
            finish(MatchResult.Outcome.DEFENDERS_WIN, MatchResult.Reason.TIME_EXPIRED);
        }
    }

    /** Call when an attacker's death is confirmed (a ticket is spent on confirmed death). */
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
