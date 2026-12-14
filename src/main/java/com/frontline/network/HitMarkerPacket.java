package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record HitMarkerPacket(boolean kill) {

    public static void encode(HitMarkerPacket p, FriendlyByteBuf b) {
        b.writeBoolean(p.kill);
    }

    public static HitMarkerPacket decode(FriendlyByteBuf b) {
        return new HitMarkerPacket(b.readBoolean());
    }

    public static void handle(HitMarkerPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleHitMarker(p)));
        c.setPacketHandled(true);
    }
}
