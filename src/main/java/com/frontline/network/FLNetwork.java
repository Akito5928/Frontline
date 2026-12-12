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
    }
}
