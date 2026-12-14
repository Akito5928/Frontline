package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server -> client match status for the HUD (sent every 10 ticks, small). Names/ids are short strings. */
public record HudPacket(byte state, short tickets, int remainingTicks, byte sector, byte sectorCount,
                        List<ObjectiveStatus> objectives, byte team, short hp, short armor, byte life,
                        short respawnTicks, short downTicks, short reviveTicks,
                        short kills, short deaths, short assists, short score, List<SquadEntry> squad,
                        String attackerName, String defenderName, int attackerColor, int defenderColor) {

    public record ObjectiveStatus(String id, byte percent) {}

    public record SquadEntry(String name, byte hpPercent, byte life, boolean leader) {}

    public static HudPacket idle() {
        return new HudPacket((byte) 0, (short) 0, 0, (byte) 0, (byte) 0, List.of(), (byte) 0, (short) 0, (short) 0,
                (byte) 0, (short) 0, (short) 0, (short) 0, (short) 0, (short) 0, (short) 0, (short) 0, List.of(),
                "", "", 0xFF8C00, 0x2F6FDE);
    }

    public static void encode(HudPacket p, FriendlyByteBuf b) {
        b.writeByte(p.state);
        b.writeShort(p.tickets);
        b.writeInt(p.remainingTicks);
        b.writeByte(p.sector);
        b.writeByte(p.sectorCount);
        b.writeByte(p.objectives.size());
        for (ObjectiveStatus o : p.objectives) {
            b.writeUtf(o.id(), 16);
            b.writeByte(o.percent());
        }
        b.writeByte(p.team);
        b.writeShort(p.hp);
        b.writeShort(p.armor);
        b.writeByte(p.life);
        b.writeShort(p.respawnTicks);
        b.writeShort(p.downTicks);
        b.writeShort(p.reviveTicks);
        b.writeShort(p.kills);
        b.writeShort(p.deaths);
        b.writeShort(p.assists);
        b.writeShort(p.score);
        b.writeByte(p.squad.size());
        for (SquadEntry s : p.squad) {
            b.writeUtf(s.name(), 24);
            b.writeByte(s.hpPercent());
            b.writeByte(s.life());
            b.writeBoolean(s.leader());
        }
        b.writeUtf(p.attackerName, 24);
        b.writeUtf(p.defenderName, 24);
        b.writeInt(p.attackerColor);
        b.writeInt(p.defenderColor);
    }

    public static HudPacket decode(FriendlyByteBuf b) {
        byte state = b.readByte();
        short tickets = b.readShort();
        int remaining = b.readInt();
        byte sector = b.readByte();
        byte sectorCount = b.readByte();
        int n = b.readByte();
        List<ObjectiveStatus> objectives = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            objectives.add(new ObjectiveStatus(b.readUtf(16), b.readByte()));
        }
        byte team = b.readByte();
        short hp = b.readShort();
        short armor = b.readShort();
        byte life = b.readByte();
        short respawn = b.readShort();
        short down = b.readShort();
        short revive = b.readShort();
        short kills = b.readShort();
        short deaths = b.readShort();
        short assists = b.readShort();
        short score = b.readShort();
        int m = b.readByte();
        List<SquadEntry> squad = new ArrayList<>();
        for (int i = 0; i < m; i++) {
            squad.add(new SquadEntry(b.readUtf(24), b.readByte(), b.readByte(), b.readBoolean()));
        }
        String attackerName = b.readUtf(24);
        String defenderName = b.readUtf(24);
        int attackerColor = b.readInt();
        int defenderColor = b.readInt();
        return new HudPacket(state, tickets, remaining, sector, sectorCount, objectives, team, hp, armor, life,
                respawn, down, revive, kills, deaths, assists, score, squad,
                attackerName, defenderName, attackerColor, defenderColor);
    }

    public static void handle(HudPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleHud(p)));
        c.setPacketHandled(true);
    }
}
