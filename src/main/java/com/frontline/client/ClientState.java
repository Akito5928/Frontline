package com.frontline.client;

import com.frontline.loadout.ClassDefinition;
import com.frontline.network.HudPacket;
import com.frontline.network.ResultsPacket;

import java.util.List;

/** Client-side transient state (HUD data, menu selection, last results). */
public final class ClientState {
    public static volatile String lastPing = "-";
    public static volatile HudPacket hud;
    public static volatile List<ClassDefinition> options = List.of();
    public static volatile ResultsPacket pendingResults;

    // Deploy menu selection
    public static int team = 0;
    public static int classIdx = 0;
    public static int primaryIdx = 0;
    public static int sizeIdx = 0;
    public static final int[] SIZES = {4, 6, 8};

    private ClientState() {}

    public static ClassDefinition currentClass() {
        if (options.isEmpty()) {
            return null;
        }
        classIdx = Math.floorMod(classIdx, options.size());
        return options.get(classIdx);
    }
}
