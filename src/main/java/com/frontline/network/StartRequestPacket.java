package com.frontline.network;

import com.frontline.game.GameManager;
import com.frontline.game.StartParams;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Client -> server REQUEST to deploy. The server validates everything; the client decides nothing. */
public record StartRequestPacket(StartParams params) {
    private static final int MAX_ATTACHMENTS = 8;

    public static void encode(StartRequestPacket p, FriendlyByteBuf b) {
        StartParams s = p.params;
        b.writeByte(s.mode());
        b.writeByte(s.side());
        b.writeUtf(s.classId(), 32);
        b.writeUtf(s.primaryId(), 64);
        b.writeShort(s.size());
        b.writeUtf(s.difficulty(), 16);
        b.writeByte(s.faction());
        b.writeByte(s.format());
        b.writeByte(Math.min(MAX_ATTACHMENTS, s.attachments().size()));
        for (int i = 0; i < Math.min(MAX_ATTACHMENTS, s.attachments().size()); i++) {
            b.writeUtf(s.attachments().get(i), 64);
        }
    }

    public static StartRequestPacket decode(FriendlyByteBuf b) {
        int mode = b.readByte();
        int side = b.readByte();
        String classId = b.readUtf(32);
        String primary = b.readUtf(64);
        int size = b.readShort();
        String difficulty = b.readUtf(16);
        int faction = b.readByte();
        int format = b.readByte();
        int n = Math.max(0, Math.min(MAX_ATTACHMENTS, b.readByte()));
        List<String> attachments = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            attachments.add(b.readUtf(64));
        }
        return new StartRequestPacket(new StartParams(mode, side, classId, primary, size, difficulty, faction, format, attachments));
    }

    public static void handle(StartRequestPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer sender = c.getSender();
            if (sender == null) {
                return;
            }
            String error = GameManager.start(sender, p.params);
            if (error != null) {
                sender.sendSystemMessage(Component.literal("[FL] " + error));
            }
        });
        c.setPacketHandled(true);
    }
}
