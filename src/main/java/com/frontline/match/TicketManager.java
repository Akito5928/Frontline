package com.frontline.match;

/** Attacker tickets. Defenders do not use tickets in Frontline. */
public final class TicketManager {
    private final int max;
    private int tickets;

    public TicketManager(int initial, int max) {
        if (max <= 0 || initial < 0 || initial > max) {
            throw new IllegalArgumentException("invalid ticket setup");
        }
        this.max = max;
        this.tickets = initial;
    }

    public int tickets() {
        return tickets;
    }

    public void consume(int amount) {
        tickets = Math.max(0, tickets - amount);
    }

    public void restore(int amount) {
        tickets = Math.min(max, tickets + amount);
    }

    public boolean isDepleted() {
        return tickets <= 0;
    }
}
