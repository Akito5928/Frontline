package com.frontline.event;

import com.frontline.FrontLineMod;
import com.frontline.entity.FLBotEntity;
import com.frontline.registry.ModEntities;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FrontLineMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CommonModEvents {
    private CommonModEvents() {}

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.TEST_BOT.get(), Mob.createMobAttributes().build());
        event.put(ModEntities.BOT.get(), FLBotEntity.createAttributes().build());
    }
}
