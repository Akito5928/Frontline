package com.frontline.client;

import com.frontline.client.screen.ResultsScreen;
import com.frontline.network.HitMarkerPacket;
import com.frontline.persistence.CareerData;
import com.frontline.network.HudPacket;
import com.frontline.network.KillFeedPacket;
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

    public static void handleKillFeed(KillFeedPacket p) {
        ClientState.KILL_FEED.add(new ClientState.FeedEntry(p.killer(), p.victim(), p.killerTeam(), p.victimTeam(),
                System.currentTimeMillis()));
        while (ClientState.KILL_FEED.size() > 6) {
            ClientState.KILL_FEED.remove(0);
        }
    }

    public static void handleHitMarker(HitMarkerPacket p) {
        ClientState.hitMarkerUntilMs = System.currentTimeMillis() + 250L;
        ClientState.hitMarkerKill = p.kill();
    }

    public static void handleResults(ResultsPacket p) {
        ClientState.pendingResults = p;
        boolean attackersWon = p.outcome() == 0;
        CareerData career = CareerStore.load();
        career.recordMatch(attackersWon == (p.team() == 0), p.kills(), p.deaths(), p.assists());
        CareerStore.save(career);
        Minecraft.getInstance().setScreen(new ResultsScreen(p));
    }
}
