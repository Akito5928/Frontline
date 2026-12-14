package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client kill feed entry. An empty killer name means no killer (bleed out, fall, ...). */
public record KillFeedPacket(String killer, String victim, byte killerTeam, byte victimTeam) {

    public static void encode(KillFeedPacket p, FriendlyByteBuf b) {
        b.writeUtf(p.killer, 24);
        b.writeUtf(p.victim, 24);
        b.writeByte(p.killerTeam);
        b.writeByte(p.victimTeam);
    }

    public static KillFeedPacket decode(FriendlyByteBuf b) {
        return new KillFeedPacket(b.readUtf(24), b.readUtf(24), b.readByte(), b.readByte());
    }

    public static void handle(KillFeedPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleKillFeed(p)));
        c.setPacketHandled(true);
    }
}
