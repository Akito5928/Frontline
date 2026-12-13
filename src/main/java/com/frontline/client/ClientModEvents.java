package com.frontline.client;

import com.frontline.FrontLineMod;
import com.frontline.client.hud.TestHud;
import com.frontline.client.render.BotRenderer;
import com.frontline.client.render.TestBotRenderer;
import com.frontline.registry.ModEntities;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FrontLineMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    public static final KeyMapping OPEN_TEST = new KeyMapping(
            "key.frontline.open_test", InputConstants.KEY_K, "key.categories.frontline");

    public static final KeyMapping OPEN_DEPLOY = new KeyMapping(
            "key.frontline.open_deploy", InputConstants.KEY_O, "key.categories.frontline");

    private ClientModEvents() {}

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.TEST_BOT.get(), TestBotRenderer::new);
        event.registerEntityRenderer(ModEntities.BOT.get(), BotRenderer::new);
    }

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_TEST);
        event.register(OPEN_DEPLOY);
    }

    @SubscribeEvent
    public static void onOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("test_hud", TestHud.OVERLAY);
    }
}
