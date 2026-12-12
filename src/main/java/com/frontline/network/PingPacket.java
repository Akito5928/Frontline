package com.frontline.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** Client -> Server request. The server answers with a PongPacket. */
public record PingPacket(long clientTimeMillis) {

    public static void encode(PingPacket p, FriendlyByteBuf buf) {
        buf.writeLong(p.clientTimeMillis);
    }

    public static PingPacket decode(FriendlyByteBuf buf) {
        return new PingPacket(buf.readLong());
    }

    public static void handle(PingPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer sender = c.getSender();
            if (sender == null) {
                return;
            }
            FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sender),
                    new PongPacket(p.clientTimeMillis, sender.server.getTickCount()));
        });
        c.setPacketHandled(true);
    }
}
