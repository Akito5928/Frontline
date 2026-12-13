package com.frontline.client;

import com.frontline.FrontLineMod;
import com.frontline.client.screen.DeployScreen;
import com.frontline.client.screen.TestScreen;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FrontLineMod.MOD_ID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private ClientForgeEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        while (ClientModEvents.OPEN_TEST.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new TestScreen());
            }
        }
        while (ClientModEvents.OPEN_DEPLOY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new DeployScreen());
            }
        }
    }
}
