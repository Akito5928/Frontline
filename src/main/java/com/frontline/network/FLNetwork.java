package com.frontline.network;

import com.frontline.FrontLineMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class FLNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(FrontLineMod.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private FLNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, PingPacket.class, PingPacket::encode, PingPacket::decode, PingPacket::handle);
        CHANNEL.registerMessage(id++, PongPacket.class, PongPacket::encode, PongPacket::decode, PongPacket::handle);
        CHANNEL.registerMessage(id++, HudPacket.class, HudPacket::encode, HudPacket::decode, HudPacket::handle);
        CHANNEL.registerMessage(id++, ResultsPacket.class, ResultsPacket::encode, ResultsPacket::decode, ResultsPacket::handle);
        CHANNEL.registerMessage(id++, OptionsPacket.class, OptionsPacket::encode, OptionsPacket::decode, OptionsPacket::handle);
        CHANNEL.registerMessage(id++, StartRequestPacket.class, StartRequestPacket::encode, StartRequestPacket::decode, StartRequestPacket::handle);
        CHANNEL.registerMessage(id++, KillFeedPacket.class, KillFeedPacket::encode, KillFeedPacket::decode, KillFeedPacket::handle);
        CHANNEL.registerMessage(id++, HitMarkerPacket.class, HitMarkerPacket::encode, HitMarkerPacket::decode, HitMarkerPacket::handle);
        CHANNEL.registerMessage(id++, PingRequestPacket.class, PingRequestPacket::encode, PingRequestPacket::decode, PingRequestPacket::handle);
        CHANNEL.registerMessage(id++, LeaveRequestPacket.class, LeaveRequestPacket::encode, LeaveRequestPacket::decode, LeaveRequestPacket::handle);
    }
}
