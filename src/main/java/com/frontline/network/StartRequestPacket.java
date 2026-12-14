package com.frontline.network;

import com.frontline.game.FrontlineGame;
import com.frontline.team.Team;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server REQUEST to deploy. The server validates everything; the client decides nothing. */
public record StartRequestPacket(byte team, String classId, String primaryId, byte teamSize, byte difficulty, byte faction) {
    private static final String[] DIFFICULTIES = {"easy", "normal", "hard"};


    public static void encode(StartRequestPacket p, FriendlyByteBuf b) {
        b.writeByte(p.team);
        b.writeUtf(p.classId, 32);
        b.writeUtf(p.primaryId, 64);
        b.writeByte(p.teamSize);
        b.writeByte(p.difficulty);
        b.writeByte(p.faction);
    }

    public static StartRequestPacket decode(FriendlyByteBuf b) {
        return new StartRequestPacket(b.readByte(), b.readUtf(32), b.readUtf(64), b.readByte(), b.readByte(), b.readByte());
    }

    public static void handle(StartRequestPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer sender = c.getSender();
            if (sender == null) {
                return;
            }
            if (p.team < 0 || p.team >= Team.values().length) {
                return;
            }
            if (p.difficulty < 0 || p.difficulty >= DIFFICULTIES.length) {
                return;
            }
            String error = FrontlineGame.start(sender, Team.values()[p.team], p.classId, p.primaryId, p.teamSize,
                    DIFFICULTIES[p.difficulty], p.faction);
            if (error != null) {
                sender.sendSystemMessage(Component.literal("[FL] " + error));
            }
        });
        c.setPacketHandled(true);
    }
}
