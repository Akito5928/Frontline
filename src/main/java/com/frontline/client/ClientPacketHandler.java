package com.frontline.client;

import com.frontline.network.PongPacket;

public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handlePong(PongPacket p) {
        long rtt = System.currentTimeMillis() - p.clientTimeMillis();
        ClientState.lastPing = rtt + " ms (server tick " + p.serverTick() + ")";
    }
}
