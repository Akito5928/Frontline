package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server -> client HUD state (sent every 10 ticks, small). The mode specific top panel is described by
 * translatable info lines, so every mode uses the same packet. Markers feed the minimap.
 */
public record HudPacket(byte mode, byte state, int remainingTicks, List<InfoLine> info, List<ObjectiveStatus> objectives,
                        byte team, short hp, short armor, byte life, short respawnTicks, short downTicks,
                        short reviveTicks, short kills, short deaths, short assists, short score,
                        List<SquadEntry> squad, List<Marker> markers,
                        String leftName, String rightName, int leftColor, int rightColor) {

    public static final byte MARKER_ENEMY = 0;
    public static final byte MARKER_PING = 1;
    public static final byte MARKER_ZONE = 2;
    public static final byte MARKER_NEXT_ZONE = 3;
    public static final byte MARKER_AIRDROP = 4;

    public record InfoLine(String key, String arg1, String arg2, int color) {}

    public record ObjectiveStatus(String id, byte percent, float x, float z, int ownerColor) {}

    public record SquadEntry(String name, byte hpPercent, byte life, boolean leader, float x, float z) {}

    public record Marker(byte type, float x, float z, float radius) {}

    public static HudPacket idle() {
        return new HudPacket((byte) 0, (byte) 0, 0, List.of(), List.of(), (byte) 0, (short) 0, (short) 0, (byte) 0,
                (short) 0, (short) 0, (short) 0, (short) 0, (short) 0, (short) 0, (short) 0, List.of(), List.of(),
                "", "", 0xFFFF8C00, 0xFF2F6FDE);
    }

    public static void encode(HudPacket p, FriendlyByteBuf b) {
        b.writeByte(p.mode);
        b.writeByte(p.state);
        b.writeInt(p.remainingTicks);
        b.writeByte(p.info.size());
        for (InfoLine l : p.info) {
            b.writeUtf(l.key(), 64);
            b.writeUtf(l.arg1(), 32);
            b.writeUtf(l.arg2(), 32);
            b.writeInt(l.color());
        }
        b.writeByte(p.objectives.size());
        for (ObjectiveStatus o : p.objectives) {
            b.writeUtf(o.id(), 16);
            b.writeByte(o.percent());
            b.writeFloat(o.x());
            b.writeFloat(o.z());
            b.writeInt(o.ownerColor());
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
            b.writeFloat(s.x());
            b.writeFloat(s.z());
        }
        b.writeShort(p.markers.size());
        for (Marker m : p.markers) {
            b.writeByte(m.type());
            b.writeFloat(m.x());
            b.writeFloat(m.z());
            b.writeFloat(m.radius());
        }
        b.writeUtf(p.leftName, 24);
        b.writeUtf(p.rightName, 24);
        b.writeInt(p.leftColor);
        b.writeInt(p.rightColor);
    }

    public static HudPacket decode(FriendlyByteBuf b) {
        byte mode = b.readByte();
        byte state = b.readByte();
        int remaining = b.readInt();
        int ni = b.readByte();
        List<InfoLine> info = new ArrayList<>();
        for (int i = 0; i < ni; i++) {
            info.add(new InfoLine(b.readUtf(64), b.readUtf(32), b.readUtf(32), b.readInt()));
        }
        int no = b.readByte();
        List<ObjectiveStatus> objectives = new ArrayList<>();
        for (int i = 0; i < no; i++) {
            objectives.add(new ObjectiveStatus(b.readUtf(16), b.readByte(), b.readFloat(), b.readFloat(), b.readInt()));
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
        int ns = b.readByte();
        List<SquadEntry> squad = new ArrayList<>();
        for (int i = 0; i < ns; i++) {
            squad.add(new SquadEntry(b.readUtf(24), b.readByte(), b.readByte(), b.readBoolean(), b.readFloat(), b.readFloat()));
        }
        int nm = b.readShort();
        List<Marker> markers = new ArrayList<>();
        for (int i = 0; i < nm; i++) {
            markers.add(new Marker(b.readByte(), b.readFloat(), b.readFloat(), b.readFloat()));
        }
        String leftName = b.readUtf(24);
        String rightName = b.readUtf(24);
        int leftColor = b.readInt();
        int rightColor = b.readInt();
        return new HudPacket(mode, state, remaining, info, objectives, team, hp, armor, life, respawn, down, revive,
                kills, deaths, assists, score, squad, markers, leftName, rightName, leftColor, rightColor);
    }

    public static void handle(HudPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleHud(p)));
        c.setPacketHandled(true);
    }
}
