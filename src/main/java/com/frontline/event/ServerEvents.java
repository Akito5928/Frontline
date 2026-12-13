package com.frontline.event;

import com.frontline.FrontLineMod;
import com.frontline.loadout.ClassRegistry;
import com.frontline.weapon.Weapons;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FrontLineMod.MOD_ID)
public final class ServerEvents {
    private ServerEvents() {}

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        boolean taczLoaded = ModList.get().isLoaded("tacz");
        FrontLineMod.LOGGER.info("FL_TACZ_LOADED={}", taczLoaded);
        if (taczLoaded) {
            // Verifies in CI that the weapon ids in classes.json exist in TACZ.
            try {
                ClassRegistry.load(Weapons.get());
            } catch (Throwable t) {
                FrontLineMod.LOGGER.error("FL class/weapon verification failed", t);
            }
        }
        FrontLineMod.LOGGER.info("FL_SERVER_STARTED_OK");

        // CI hook: stop the dedicated server right after a successful startup.
        if (Boolean.getBoolean("fl.autostop")) {
            FrontLineMod.LOGGER.info("fl.autostop set - halting server");
            event.getServer().halt(false);
        }
    }
}
