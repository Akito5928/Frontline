package com.frontline.event;

import com.frontline.FrontLineMod;
import com.frontline.command.FLCommands;
import com.frontline.game.GameManager;
import com.frontline.game.GameSession;
import com.frontline.game.MatchSession;
import com.frontline.game.PendingDeploy;
import com.frontline.loadout.ClassRegistry;
import com.frontline.network.FLNetwork;
import com.frontline.network.OptionsPacket;
import com.frontline.weapon.Weapons;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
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
import net.minecraftforge.server.ServerLifecycleHooks;

/** Server-side Forge events that drive the running match (whatever the mode). */
@Mod.EventBusSubscriber(modid = FrontLineMod.MOD_ID)
public final class GameEvents {
    private GameEvents() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        GameSession game = GameManager.current();
        if (game != null) {
            game.tick();
        }
        startPendingMatch();
    }

    /** Singleplayer: the title screen chose a loadout; start the match a moment after the player joined the FL world. */
    private static void startPendingMatch() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !PendingDeploy.isDue(server.getTickCount())) {
            return;
        }
        if (server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        String error = GameManager.start(player, PendingDeploy.params());
        PendingDeploy.clear();
        if (error != null) {
            player.sendSystemMessage(Component.literal("[FL] " + error));
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        GameSession game = GameManager.current();
        if (game != null && game.onDeath(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        GameSession game = GameManager.current();
        if (game != null) {
            event.setAmount(game.onHurt(event.getEntity(), event.getSource(), event.getAmount()));
        }
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        GameSession game = GameManager.current();
        if (game != null && game.shouldBlockDamage(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        if (Weapons.isAvailable()) {
            ClassRegistry.load(Weapons.get());
            FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new OptionsPacket(ClassRegistry.all()));
        }
        if (PendingDeploy.isActive()) {
            PendingDeploy.arm(sp.server.getTickCount() + 80L);
        }
        GameSession game = GameManager.current();
        if (game != null) {
            game.onLogin(sp);                               // takes over a BOT slot, or reclaims the old one
        } else {
            MatchSession.restoreAbandoned(sp);              // left mid-match earlier: get the old inventory back
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        GameSession game = GameManager.current();
        if (game != null) {
            game.onLogout(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        GameManager.shutdown();
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        FLCommands.register(event.getDispatcher());
    }
}
