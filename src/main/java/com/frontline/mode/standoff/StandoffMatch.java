package com.frontline.mode.standoff;

import java.util.ArrayList;
import java.util.List;

/**
 * Standoff: 2..5 teams fight over neutral points. Each owned point scores 1 per second for its owner.
 * Win by reaching the score target, or by the best score when time runs out.
 * Ties: control time, then kills, then a draw (MASTER_SPEC 4.3). Home bases are not objectives here.
 */
public final class StandoffMatch {
    public record Result(int winnerTeam, Reason reason) {
        public static final int DRAW = -1;
    }

    public enum Reason { SCORE_TARGET, TIME_EXPIRED }

    private final int teams;
    private final List<NeutralPoint> points = new ArrayList<>();
    private final int scoreTarget;
    private final int durationTicks;
    private final int[] scores;
    private final int[] controlTicks;
    private final int[] kills;
    private int elapsed;
    private Result result;

    public StandoffMatch(int teams, List<String> pointIds, int captureTicks, int scoreTarget, int durationTicks) {
        if (teams < 2 || teams > 5) {
            throw new IllegalArgumentException("teams must be 2..5");
        }
        if (pointIds.isEmpty() || scoreTarget <= 0 || durationTicks <= 0) {
            throw new IllegalArgumentException("invalid standoff setup");
        }
        this.teams = teams;
        this.scoreTarget = scoreTarget;
        this.durationTicks = durationTicks;
        this.scores = new int[teams];
        this.controlTicks = new int[teams];
        this.kills = new int[teams];
        for (String id : pointIds) {
            points.add(new NeutralPoint(id, captureTicks));
        }
    }

    /** @param countsPerPoint for each point, the player count per team inside it. */
    public void tick(List<int[]> countsPerPoint) {
        if (result != null) {
            return;
        }
        elapsed++;
        for (int i = 0; i < points.size(); i++) {
            NeutralPoint p = points.get(i);
            p.tick(countsPerPoint.get(i));
            if (p.owner() != NeutralPoint.NO_TEAM) {
                controlTicks[p.owner()]++;
                if (elapsed % 20 == 0) {
                    scores[p.owner()]++;
                }
            }
        }
        for (int s : scores) {
            if (s >= scoreTarget) {
                result = new Result(decideWinner(), Reason.SCORE_TARGET);
                return;
            }
        }
        if (elapsed >= durationTicks) {
            result = new Result(decideWinner(), Reason.TIME_EXPIRED);
        }
    }

    public void onKill(int team) {
        kills[team]++;
    }

    private int decideWinner() {
        int[][] keys = {scores, controlTicks, kills};
        List<Integer> candidates = new ArrayList<>();
        for (int t = 0; t < teams; t++) {
            candidates.add(t);
        }
        for (int[] key : keys) {
            int best = Integer.MIN_VALUE;
            for (int t : candidates) {
                best = Math.max(best, key[t]);
            }
            List<Integer> next = new ArrayList<>();
            for (int t : candidates) {
                if (key[t] == best) {
                    next.add(t);
                }
            }
            candidates = next;
            if (candidates.size() == 1) {
                return candidates.get(0);
            }
        }
        return Result.DRAW;
    }

    public int score(int team) { return scores[team]; }
    public int controlTicks(int team) { return controlTicks[team]; }
    public int elapsedTicks() { return elapsed; }
    public Result result() { return result; }
    public List<NeutralPoint> points() { return List.copyOf(points); }
}
