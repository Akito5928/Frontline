package com.frontline;

import com.frontline.network.FLNetwork;
import com.frontline.registry.ModEntities;
import com.frontline.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(FrontLineMod.MOD_ID)
public class FrontLineMod {
    public static final String MOD_ID = "frontline";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FrontLineMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITY_TYPES.register(modBus);
        ModItems.ITEMS.register(modBus);
        modBus.addListener(this::commonSetup);
        LOGGER.info("FrontLine - Operation Zero - constructing (Phase 0)");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(FLNetwork::register);
    }
}
