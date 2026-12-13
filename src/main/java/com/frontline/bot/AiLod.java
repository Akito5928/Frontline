package com.frontline.bot;

/** Level of detail for BOT AI: far-away, non-fighting BOTs think less often (MASTER_SPEC 8.5). */
public enum AiLod {
    FULL(1), REDUCED(2), MINIMAL(4);

    private final int multiplier;

    AiLod(int multiplier) {
        this.multiplier = multiplier;
    }

    public int multiplier() {
        return multiplier;
    }

    public static AiLod classify(double distanceToNearestHuman, boolean inCombat) {
        if (inCombat || distanceToNearestHuman <= 32.0) {
            return FULL;
        }
        return distanceToNearestHuman <= 64.0 ? REDUCED : MINIMAL;
    }
}
