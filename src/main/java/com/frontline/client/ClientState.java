package com.frontline.client;

import com.frontline.game.StartParams;
import com.frontline.loadout.ClassDefinition;
import com.frontline.network.HudPacket;
import com.frontline.network.ResultsPacket;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Client-side transient state: HUD data, kill feed, menu selections, last results. */
public final class ClientState {
    public record FeedEntry(String killer, String victim, byte killerTeam, byte victimTeam, long timeMs) {}

    public static volatile String lastPing = "-";
    public static volatile HudPacket hud;
    public static volatile List<ClassDefinition> options = List.of();
    public static volatile ResultsPacket pendingResults;
    public static final List<FeedEntry> KILL_FEED = new CopyOnWriteArrayList<>();
    public static volatile long hitMarkerUntilMs;
    public static volatile boolean hitMarkerKill;
    public static volatile String launchError = "";

    public static final int[] FRONTLINE_SIZES = {4, 8, 16, 32};
    public static final int[] STANDOFF_SIZES = {4, 6, 8, 12};
    public static final int[] BR_PARTICIPANTS = {20, 40, 60, 100};
    public static final int[] BR_FORMATS = {1, 2, 4};
    public static final int[] STANDOFF_TEAMS = {2, 3, 4, 5};
    public static final String[] DIFFICULTIES = {"easy", "normal", "hard", "elite"};
    public static final String[] ATTACHMENT_SLOTS = {"scope", "muzzle", "grip", "laser", "stock", "extended_mag"};

    // Deploy flow selections
    public static int mode = StartParams.FRONTLINE;
    public static int team = 0;
    public static int classIdx = 0;
    public static int primaryIdx = 0;
    public static int sizeIdx = 0;
    public static int standoffSizeIdx = 1;
    public static int participantsIdx = 0;
    public static int brFormatIdx = 0;
    public static int teamsIdx = 1;
    public static int difficultyIdx = 0;
    public static int factionIdx = 0;
    public static final int[] ATTACHMENT_CHOICE = {-1, -1, -1, -1, -1, -1};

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

    public static int sizeForMode() {
        return switch (mode) {
            case StartParams.BATTLE_ROYALE -> BR_PARTICIPANTS[Math.floorMod(participantsIdx, BR_PARTICIPANTS.length)];
            case StartParams.STANDOFF -> STANDOFF_SIZES[Math.floorMod(standoffSizeIdx, STANDOFF_SIZES.length)];
            default -> FRONTLINE_SIZES[Math.floorMod(sizeIdx, FRONTLINE_SIZES.length)];
        };
    }

    public static int formatForMode() {
        return switch (mode) {
            case StartParams.BATTLE_ROYALE -> BR_FORMATS[Math.floorMod(brFormatIdx, BR_FORMATS.length)];
            case StartParams.STANDOFF -> STANDOFF_TEAMS[Math.floorMod(teamsIdx, STANDOFF_TEAMS.length)];
            default -> 0;
        };
    }

    public static List<String> chosenAttachments() {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < ATTACHMENT_SLOTS.length; i++) {
            List<String> ids = AttachmentCatalog.slots().getOrDefault(ATTACHMENT_SLOTS[i], List.of());
            int choice = ATTACHMENT_CHOICE[i];
            if (choice >= 0 && choice < ids.size()) {
                result.add(ids.get(choice));
            }
        }
        return result;
    }

    public static StartParams startParams() {
        ClassDefinition c = currentClass();
        String classId = c == null ? "" : c.id();
        String primary = c == null || c.primaries().isEmpty() ? ""
                : c.primaries().get(Math.floorMod(primaryIdx, c.primaries().size()));
        return new StartParams(mode, team, classId, primary, sizeForMode(),
                DIFFICULTIES[Math.floorMod(difficultyIdx, DIFFICULTIES.length)], factionIdx, formatForMode(), chosenAttachments());
    }
}
