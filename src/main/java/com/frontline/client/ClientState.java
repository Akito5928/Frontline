package com.frontline.client;

/** Client-side transient state shown by the Phase 0 screen/HUD. */
public final class ClientState {
    public static volatile String lastPing = "-";

    private ClientState() {}
}
