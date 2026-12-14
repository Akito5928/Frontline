package com.frontline.event;

import com.frontline.FrontLineMod;
import com.frontline.command.FLCommands;
import com.frontline.game.FrontlineGame;
import com.frontline.loadout.ClassRegistry;
import com.frontline.network.FLNetwork;
import com.frontline.network.OptionsPacket;
import com.frontline.weapon.Weapons;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Server-side Forge events that drive the Frontline match. */
@Mod.EventBusSubscriber(modid = FrontLineMod.MOD_ID)
public final class GameEvents {
    private GameEvents() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        FrontlineGame game = FrontlineGame.get();
        if (game != null) {
            game.tick();
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        FrontlineGame game = FrontlineGame.get();
        if (game != null && game.onDeath(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        FrontlineGame game = FrontlineGame.get();
        if (game != null && game.shouldBlockDamage(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        FrontlineGame game = FrontlineGame.get();
        if (game != null) {
            event.setAmount(game.onHurt(event.getEntity(), event.getSource(), event.getAmount()));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && Weapons.isAvailable()) {
            ClassRegistry.load(Weapons.get());
            FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new OptionsPacket(ClassRegistry.all()));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        FrontlineGame game = FrontlineGame.get();
        if (game != null) {
            game.onLogout(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        FrontlineGame.shutdown();
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        FLCommands.register(event.getDispatcher());
    }
}
