package com.frontline.network;

import com.frontline.game.GameManager;
import com.frontline.game.GameSession;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server ping REQUEST. The server finds what the player is looking at itself. kind: 0 context, 1 danger, 2 move. */
public record PingRequestPacket(byte kind) {

    public static void encode(PingRequestPacket p, FriendlyByteBuf b) {
        b.writeByte(p.kind);
    }

    public static PingRequestPacket decode(FriendlyByteBuf b) {
        return new PingRequestPacket(b.readByte());
    }

    public static void handle(PingRequestPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer sender = c.getSender();
            GameSession game = GameManager.current();
            if (sender != null && game != null && p.kind >= 0 && p.kind <= 2) {
                game.handlePing(sender, p.kind);
            }
        });
        c.setPacketHandled(true);
    }
}
