package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** result: 0 win, 1 loss, 2 draw (from the receiving player's point of view). placement: 0 when not used. */
public record ResultsPacket(byte mode, byte result, String reasonKey, short kills, short deaths, short assists,
                            short score, short placement, String winnerName) {

    public static void encode(ResultsPacket p, FriendlyByteBuf b) {
        b.writeByte(p.mode);
        b.writeByte(p.result);
        b.writeUtf(p.reasonKey, 80);
        b.writeShort(p.kills);
        b.writeShort(p.deaths);
        b.writeShort(p.assists);
        b.writeShort(p.score);
        b.writeShort(p.placement);
        b.writeUtf(p.winnerName, 32);
    }

    public static ResultsPacket decode(FriendlyByteBuf b) {
        return new ResultsPacket(b.readByte(), b.readByte(), b.readUtf(80), b.readShort(), b.readShort(), b.readShort(),
                b.readShort(), b.readShort(), b.readUtf(32));
    }

    public static void handle(ResultsPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleResults(p)));
        c.setPacketHandled(true);
    }
}
