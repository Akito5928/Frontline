package com.frontline.client;

import com.frontline.FrontLineMod;
import com.frontline.client.screen.ModeSelectScreen;
import com.frontline.client.screen.FlPauseScreen;
import com.frontline.client.screen.FlTitleScreen;
import com.frontline.client.screen.TestScreen;
import com.frontline.network.FLNetwork;
import com.frontline.network.PingRequestPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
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
                mc.setScreen(new ModeSelectScreen(null));
            }
        }
        while (ClientModEvents.PING_CONTEXT.consumeClick()) {
            sendPing(mc, 0);
        }
        while (ClientModEvents.PING_DANGER.consumeClick()) {
            sendPing(mc, 1);
        }
        while (ClientModEvents.PING_MOVE.consumeClick()) {
            sendPing(mc, 2);
        }
    }

    private static void sendPing(Minecraft mc, int kind) {
        if (mc.player != null && mc.screen == null && ClientState.matchActive()) {
            FLNetwork.CHANNEL.sendToServer(new PingRequestPacket((byte) kind));
        }
    }

    /** During a match FL draws its own health and armor, so the vanilla bars are hidden. */
    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (!ClientState.matchActive()) {
            return;
        }
        if (event.getOverlay() == VanillaGuiOverlay.PLAYER_HEALTH.type()
                || event.getOverlay() == VanillaGuiOverlay.ARMOR_LEVEL.type()
                || event.getOverlay() == VanillaGuiOverlay.FOOD_LEVEL.type()) {
            event.setCanceled(true);
        }
    }

    /** FL replaces the title screen, and during a match also the pause menu. */
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof TitleScreen) {
            event.setNewScreen(new FlTitleScreen());      // FL owns the title screen (MASTER_SPEC 9.1)
        } else if (ClientState.matchActive() && event.getNewScreen() instanceof PauseScreen) {
            event.setNewScreen(new FlPauseScreen());
        }
    }
}
