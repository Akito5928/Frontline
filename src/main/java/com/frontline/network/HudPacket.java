package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client match status for the HUD (sent every 10 ticks, small fixed size). */
public record HudPacket(byte state, short tickets, int remainingTicks, byte activeIndex, byte objectiveCount,
                        byte progressPercent, byte team, short respawnTicks, short kills, short deaths) {

    public static void encode(HudPacket p, FriendlyByteBuf b) {
        b.writeByte(p.state);
        b.writeShort(p.tickets);
        b.writeInt(p.remainingTicks);
        b.writeByte(p.activeIndex);
        b.writeByte(p.objectiveCount);
        b.writeByte(p.progressPercent);
        b.writeByte(p.team);
        b.writeShort(p.respawnTicks);
        b.writeShort(p.kills);
        b.writeShort(p.deaths);
    }

    public static HudPacket decode(FriendlyByteBuf b) {
        return new HudPacket(b.readByte(), b.readShort(), b.readInt(), b.readByte(), b.readByte(), b.readByte(),
                b.readByte(), b.readShort(), b.readShort(), b.readShort());
    }

    public static void handle(HudPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleHud(p)));
        c.setPacketHandled(true);
    }
}
