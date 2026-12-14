package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ResultsPacket(byte outcome, byte reason, short kills, short deaths, short assists, short score, byte team) {

    public static void encode(ResultsPacket p, FriendlyByteBuf b) {
        b.writeByte(p.outcome);
        b.writeByte(p.reason);
        b.writeShort(p.kills);
        b.writeShort(p.deaths);
        b.writeShort(p.assists);
        b.writeShort(p.score);
        b.writeByte(p.team);
    }

    public static ResultsPacket decode(FriendlyByteBuf b) {
        return new ResultsPacket(b.readByte(), b.readByte(), b.readShort(), b.readShort(), b.readShort(),
                b.readShort(), b.readByte());
    }

    public static void handle(ResultsPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleResults(p)));
        c.setPacketHandled(true);
    }
}
