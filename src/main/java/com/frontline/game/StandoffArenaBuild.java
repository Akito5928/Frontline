package com.frontline.game;

import net.minecraft.server.level.ServerLevel;

/** Thin wrapper kept separate so the build step is easy to find (and to replace with a staged builder later). */
final class StandoffArenaBuild {
    private StandoffArenaBuild() {}

    static void run(ServerLevel level, StandoffLayout layout, int teams) {
        ArenaBuilder.buildStandoff(level, layout, teams);
    }
}
