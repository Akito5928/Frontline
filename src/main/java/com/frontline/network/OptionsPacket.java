package com.frontline.network;

import com.frontline.client.ClientPacketHandler;
import com.frontline.loadout.ClassDefinition;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the classes and primary weapons the menu may offer (validated again on the server). */
public record OptionsPacket(List<ClassDefinition> classes) {

    public static void encode(OptionsPacket p, FriendlyByteBuf b) {
        b.writeVarInt(p.classes.size());
        for (ClassDefinition c : p.classes) {
            b.writeUtf(c.id());
            b.writeVarInt(c.primaries().size());
            for (String w : c.primaries()) {
                b.writeUtf(w);
            }
            b.writeUtf(c.secondary() == null ? "" : c.secondary());
            b.writeVarInt(c.armor());
            b.writeVarInt(c.medkits());
            b.writeVarInt(c.botPool());
            b.writeVarInt(c.gadgets().size());
            for (java.util.Map.Entry<String, Integer> g : c.gadgets().entrySet()) {
                b.writeUtf(g.getKey());
                b.writeVarInt(g.getValue());
            }
        }
    }

    public static OptionsPacket decode(FriendlyByteBuf b) {
        int n = b.readVarInt();
        List<ClassDefinition> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String id = b.readUtf();
            int m = b.readVarInt();
            List<String> primaries = new ArrayList<>();
            for (int j = 0; j < m; j++) {
                primaries.add(b.readUtf());
            }
            String sec = b.readUtf();
            int armor = b.readVarInt();
            int medkits = b.readVarInt();
            int botPool = b.readVarInt();
            int ng = b.readVarInt();
            java.util.Map<String, Integer> gadgets = new java.util.LinkedHashMap<>();
            for (int j = 0; j < ng; j++) {
                gadgets.put(b.readUtf(), b.readVarInt());
            }
            list.add(new ClassDefinition(id, primaries, sec.isEmpty() ? null : sec, armor, medkits, gadgets, botPool));
        }
        return new OptionsPacket(list);
    }

    public static void handle(OptionsPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleOptions(p)));
        c.setPacketHandled(true);
    }
}
