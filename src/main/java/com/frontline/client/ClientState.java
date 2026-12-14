package com.frontline.client;

import com.frontline.loadout.ClassDefinition;
import com.frontline.network.HudPacket;
import com.frontline.network.ResultsPacket;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Client-side transient state (HUD data, kill feed, menu selection, last results). */
public final class ClientState {
    public record FeedEntry(String killer, String victim, byte killerTeam, byte victimTeam, long timeMs) {}

    public static volatile String lastPing = "-";
    public static volatile HudPacket hud;
    public static volatile List<ClassDefinition> options = List.of();
    public static volatile ResultsPacket pendingResults;
    public static final List<FeedEntry> KILL_FEED = new CopyOnWriteArrayList<>();
    public static volatile long hitMarkerUntilMs;
    public static volatile boolean hitMarkerKill;

    // Deploy menu selection
    public static int team = 0;
    public static int classIdx = 0;
    public static int primaryIdx = 0;
    public static int sizeIdx = 0;
    public static int factionIdx = 0;
    public static volatile String launchError = "";
    public static int difficultyIdx = 0;   // 0 = easy (default), 1 = normal, 2 = hard
    public static final String[] DIFFICULTIES = {"easy", "normal", "hard"};
    public static final int[] SIZES = {4, 6, 8};

    private ClientState() {}

    public static ClassDefinition currentClass() {
        if (options.isEmpty()) {
            return null;
        }
        classIdx = Math.floorMod(classIdx, options.size());
        return options.get(classIdx);
    }

    /** True while a match is in briefing, running or showing results (MatchState ordinals 3..6). */
    public static boolean matchActive() {
        HudPacket h = hud;
        return h != null && h.state() >= 3 && h.state() <= 6;
    }
}
