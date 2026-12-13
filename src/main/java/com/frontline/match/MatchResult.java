package com.frontline.match;

public record MatchResult(Outcome outcome, Reason reason) {
    public enum Outcome { ATTACKERS_WIN, DEFENDERS_WIN }

    public enum Reason { HQ_CAPTURED, TICKETS_DEPLETED, TIME_EXPIRED }
}
