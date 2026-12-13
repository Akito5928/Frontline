package com.frontline.command;

import com.frontline.game.FrontlineGame;
import com.frontline.loadout.ClassDefinition;
import com.frontline.loadout.ClassRegistry;
import com.frontline.team.Team;
import com.frontline.weapon.Weapons;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class FLCommands {
    private FLCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("fl")
                .then(Commands.literal("start")
                        .executes(ctx -> start(ctx.getSource(), 4, "normal"))
                        .then(Commands.argument("teamSize", IntegerArgumentType.integer(2, 8))
                                .executes(ctx -> start(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "teamSize"), "normal"))
                                .then(Commands.argument("difficulty", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"easy", "normal", "hard"}, b))
                                        .executes(ctx -> start(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "teamSize"),
                                                StringArgumentType.getString(ctx, "difficulty"))))))
                .then(Commands.literal("stop").executes(ctx -> {
                    FrontlineGame.shutdown();
                    ctx.getSource().sendSuccess(() -> Component.literal("[FL] Match stopped."), false);
                    return 1;
                }))
                .then(Commands.literal("status").executes(ctx -> {
                    String s = FrontlineGame.get() == null ? "no match running" : "match running";
                    ctx.getSource().sendSuccess(() -> Component.literal("[FL] " + s), false);
                    return 1;
                })));
    }

    private static int start(CommandSourceStack source, int teamSize, String difficulty) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (Exception e) {
            source.sendFailure(Component.literal("[FL] Players only."));
            return 0;
        }
        if (!Weapons.isAvailable()) {
            source.sendFailure(Component.literal("[FL] TACZ is not loaded."));
            return 0;
        }
        ClassRegistry.load(Weapons.get());
        ClassDefinition cls = ClassRegistry.all().isEmpty() ? null : ClassRegistry.all().get(0);
        if (cls == null) {
            source.sendFailure(Component.literal("[FL] No valid class/weapon found in TACZ."));
            return 0;
        }
        String error = FrontlineGame.start(player, Team.ATTACKERS, cls.id(), cls.primaries().get(0), teamSize, difficulty);
        if (error != null) {
            source.sendFailure(Component.literal("[FL] " + error));
            return 0;
        }
        return 1;
    }
}
