package com.frontline.command;

import com.frontline.game.GameManager;
import com.frontline.game.StartParams;
import com.frontline.loadout.ClassDefinition;
import com.frontline.loadout.ClassRegistry;
import com.frontline.weapon.Weapons;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * /fl start [teamSize 2-32] [difficulty]        Frontline
 * /fl standoff [teams 2-5] [teamSize] [diff]    Standoff
 * /fl br [solo|duo|squad] [participants] [diff] Battle Royale
 * /fl stop, /fl status
 */
public final class FLCommands {
    private static final String[] DIFFICULTIES = {"easy", "normal", "hard", "elite"};

    private FLCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("fl");

        root.then(Commands.literal("start")
                .executes(ctx -> frontline(ctx.getSource(), 4, "normal"))
                .then(Commands.argument("teamSize", IntegerArgumentType.integer(2, 32))
                        .executes(ctx -> frontline(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "teamSize"), "normal"))
                        .then(Commands.argument("difficulty", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(DIFFICULTIES, b))
                                .executes(ctx -> frontline(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "teamSize"),
                                        StringArgumentType.getString(ctx, "difficulty"))))));

        root.then(Commands.literal("standoff")
                .executes(ctx -> standoff(ctx.getSource(), 3, 6, "normal"))
                .then(Commands.argument("teams", IntegerArgumentType.integer(2, 5))
                        .executes(ctx -> standoff(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "teams"), 6, "normal"))
                        .then(Commands.argument("teamSize", IntegerArgumentType.integer(2, 16))
                                .executes(ctx -> standoff(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "teams"),
                                        IntegerArgumentType.getInteger(ctx, "teamSize"), "normal"))
                                .then(Commands.argument("difficulty", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(DIFFICULTIES, b))
                                        .executes(ctx -> standoff(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "teams"),
                                                IntegerArgumentType.getInteger(ctx, "teamSize"),
                                                StringArgumentType.getString(ctx, "difficulty")))))));

        root.then(Commands.literal("br")
                .executes(ctx -> royale(ctx.getSource(), "solo", 20, "normal"))
                .then(Commands.argument("format", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"solo", "duo", "squad"}, b))
                        .executes(ctx -> royale(ctx.getSource(), StringArgumentType.getString(ctx, "format"), 20, "normal"))
                        .then(Commands.argument("participants", IntegerArgumentType.integer(8, 100))
                                .executes(ctx -> royale(ctx.getSource(), StringArgumentType.getString(ctx, "format"),
                                        IntegerArgumentType.getInteger(ctx, "participants"), "normal"))
                                .then(Commands.argument("difficulty", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(DIFFICULTIES, b))
                                        .executes(ctx -> royale(ctx.getSource(), StringArgumentType.getString(ctx, "format"),
                                                IntegerArgumentType.getInteger(ctx, "participants"),
                                                StringArgumentType.getString(ctx, "difficulty")))))));

        root.then(Commands.literal("stop").executes(ctx -> {
            GameManager.shutdown();
            ctx.getSource().sendSuccess(() -> Component.literal("[FL] Match stopped."), false);
            return 1;
        }));
        root.then(Commands.literal("status").executes(ctx -> {
            String s = GameManager.current() == null ? "no match running" : "match running";
            ctx.getSource().sendSuccess(() -> Component.literal("[FL] " + s), false);
            return 1;
        }));
        dispatcher.register(root);
    }

    private static int frontline(CommandSourceStack source, int teamSize, String difficulty) {
        ClassDefinition cls = firstClass(source);
        if (cls == null) {
            return 0;
        }
        return run(source, new StartParams(StartParams.FRONTLINE, 0, cls.id(), cls.primaries().get(0), teamSize, difficulty,
                0, 0, List.of()));
    }

    private static int standoff(CommandSourceStack source, int teams, int teamSize, String difficulty) {
        ClassDefinition cls = firstClass(source);
        if (cls == null) {
            return 0;
        }
        return run(source, new StartParams(StartParams.STANDOFF, 0, cls.id(), cls.primaries().get(0), teamSize, difficulty,
                0, teams, List.of()));
    }

    private static int royale(CommandSourceStack source, String format, int participants, String difficulty) {
        int teamSize = switch (format) {
            case "duo" -> 2;
            case "squad" -> 4;
            default -> 1;
        };
        return run(source, new StartParams(StartParams.BATTLE_ROYALE, 0, "", "", participants, difficulty, 0, teamSize, List.of()));
    }

    private static ClassDefinition firstClass(CommandSourceStack source) {
        if (!Weapons.isAvailable()) {
            source.sendFailure(Component.literal("[FL] TACZ is not loaded."));
            return null;
        }
        ClassRegistry.load(Weapons.get());
        ClassDefinition cls = ClassRegistry.all().isEmpty() ? null : ClassRegistry.all().get(0);
        if (cls == null) {
            source.sendFailure(Component.literal("[FL] No valid class/weapon found in TACZ."));
        }
        return cls;
    }

    private static int run(CommandSourceStack source, StartParams params) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (Exception e) {
            source.sendFailure(Component.literal("[FL] Players only."));
            return 0;
        }
        String error = GameManager.start(player, params);
        if (error != null) {
            source.sendFailure(Component.literal("[FL] " + error));
            return 0;
        }
        return 1;
    }
}
