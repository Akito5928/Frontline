package com.frontline.bot;

/** Staggers BOT work across ticks so not every BOT does heavy work in the same tick. */
public final class AiScheduler {
    private AiScheduler() {}

    public static boolean shouldRun(int botId, long tick, int baseIntervalTicks, AiLod lod) {
        int interval = Math.max(1, baseIntervalTicks) * lod.multiplier();
        return Math.floorMod(tick + botId, (long) interval) == 0;
    }
}
