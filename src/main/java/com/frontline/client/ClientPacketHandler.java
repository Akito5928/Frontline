package com.frontline.client;

import com.frontline.client.screen.ResultsScreen;
import com.frontline.network.HudPacket;
import com.frontline.network.OptionsPacket;
import com.frontline.network.PongPacket;
import com.frontline.network.ResultsPacket;
import net.minecraft.client.Minecraft;

public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handlePong(PongPacket p) {
        long rtt = System.currentTimeMillis() - p.clientTimeMillis();
        ClientState.lastPing = rtt + " ms (server tick " + p.serverTick() + ")";
    }

    public static void handleHud(HudPacket p) {
        ClientState.hud = p;
    }

    public static void handleOptions(OptionsPacket p) {
        ClientState.options = p.classes();
    }

    public static void handleResults(ResultsPacket p) {
        ClientState.pendingResults = p;
        Minecraft.getInstance().setScreen(new ResultsScreen(p));
    }
}
