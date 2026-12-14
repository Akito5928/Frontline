package com.frontline.client;

import com.frontline.FrontLineMod;
import com.frontline.client.screen.FlTitleScreen;
import com.frontline.game.PendingDeploy;
import com.frontline.loadout.ClassDefinition;
import com.frontline.network.FLNetwork;
import com.frontline.network.StartRequestPacket;
import com.frontline.team.Team;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Menu level actions: deploy into a match (creating the FL world when needed) and return to the title screen. */
public final class MenuActions {
    private static final String WORLD_NAME = "FrontLine_Arena";

    private MenuActions() {}

    /** DEPLOY from the briefing screen. */
    public static void deploy(Minecraft mc, Screen from) {
        ClientState.launchError = "";
        ClassDefinition cls = ClientState.currentClass();
        if (cls == null || cls.primaries().isEmpty()) {
            ClientState.launchError = "No class data available.";
            return;
        }
        String primary = cls.primaries().get(Math.floorMod(ClientState.primaryIdx, cls.primaries().size()));
        int size = ClientState.SIZES[ClientState.sizeIdx % ClientState.SIZES.length];
        String difficulty = ClientState.DIFFICULTIES[ClientState.difficultyIdx % 3];
        Team team = ClientState.team == 0 ? Team.ATTACKERS : Team.DEFENDERS;

        if (mc.level != null && mc.player != null) {
            // Already in a world (e.g. a dedicated server): ask the server to start the match.
            FLNetwork.CHANNEL.sendToServer(new StartRequestPacket((byte) ClientState.team, cls.id(), primary,
                    (byte) size, (byte) (ClientState.difficultyIdx % 3), (byte) ClientState.factionIdx));
            mc.setScreen(null);
            return;
        }
        PendingDeploy.set(team, cls.id(), primary, size, difficulty, ClientState.factionIdx);
        try {
            launchWorld(mc, from);
        } catch (RuntimeException e) {
            PendingDeploy.clear();
            FrontLineMod.LOGGER.error("Could not open the FL world", e);
            ClientState.launchError = "Could not open the FL world: " + e.getMessage();
        }
    }

    /** Opens the dedicated Superflat FL world (created on first use) and joins it. */
    private static void launchWorld(Minecraft mc, Screen from) {
        if (mc.getLevelSource().levelExists(WORLD_NAME)) {
            mc.createWorldOpenFlows().loadLevel(from, WORLD_NAME);
            return;
        }
        LevelSettings settings = new LevelSettings(WORLD_NAME, GameType.SURVIVAL, false, Difficulty.NORMAL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        WorldOptions options = new WorldOptions(0L, false, false);
        mc.createWorldOpenFlows().createFreshLevel(WORLD_NAME, settings, options, registries ->
                registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions());
    }

    /** Leaves the current world and shows the FL title screen. */
    public static void returnToTitle(Minecraft mc) {
        if (mc.level != null) {
            boolean local = mc.isLocalServer();
            mc.level.disconnect();
            if (local) {
                mc.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
            } else {
                mc.clearLevel();
            }
        }
        mc.setScreen(new FlTitleScreen());
    }
}
