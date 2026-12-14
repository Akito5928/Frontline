package com.frontline.network;

import com.frontline.game.FrontlineGame;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the player wants to leave the match (pause menu). */
public record LeaveRequestPacket() {

    public static void encode(LeaveRequestPacket p, FriendlyByteBuf b) {
    }

    public static LeaveRequestPacket decode(FriendlyByteBuf b) {
        return new LeaveRequestPacket();
    }

    public static void handle(LeaveRequestPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer sender = c.getSender();
            FrontlineGame game = FrontlineGame.get();
            if (sender != null && game != null) {
                game.leave(sender);
            }
        });
        c.setPacketHandled(true);
    }
}
