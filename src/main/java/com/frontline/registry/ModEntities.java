package com.frontline.registry;

import com.frontline.FrontLineMod;
import com.frontline.entity.FLBotEntity;
import com.frontline.entity.TestBotEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, FrontLineMod.MOD_ID);

    public static final RegistryObject<EntityType<TestBotEntity>> TEST_BOT = ENTITY_TYPES.register("test_bot",
            () -> EntityType.Builder.of(TestBotEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(new ResourceLocation(FrontLineMod.MOD_ID, "test_bot").toString()));

    public static final RegistryObject<EntityType<FLBotEntity>> BOT = ENTITY_TYPES.register("bot",
            () -> EntityType.Builder.of(FLBotEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(new ResourceLocation(FrontLineMod.MOD_ID, "bot").toString()));

    private ModEntities() {}
}
