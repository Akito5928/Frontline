package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> Client reply. Client-only work is isolated in ClientPacketHandler. */
public record PongPacket(long clientTimeMillis, int serverTick) {

    public static void encode(PongPacket p, FriendlyByteBuf buf) {
        buf.writeLong(p.clientTimeMillis);
        buf.writeInt(p.serverTick);
    }

    public static PongPacket decode(FriendlyByteBuf buf) {
        return new PongPacket(buf.readLong(), buf.readInt());
    }

    public static void handle(PongPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handlePong(p)));
        c.setPacketHandled(true);
    }
}
