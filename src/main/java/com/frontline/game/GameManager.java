package com.frontline.game;

import com.frontline.FrontLineMod;
import com.frontline.bot.BotProfile;
import com.frontline.loadout.ClassDefinition;
import com.frontline.loadout.ClassRegistry;
import com.frontline.loadout.LoadoutValidator;
import com.frontline.team.Team;
import com.frontline.weapon.Weapons;
import net.minecraft.server.level.ServerPlayer;

/** Holds the one running match and starts new ones. All validation of what a client asks for happens here. */
public final class GameManager {
    private static GameSession current;

    private GameManager() {}

    public static GameSession current() {
        return current;
    }

    static void set(GameSession session) {
        current = session;
    }

    static void clear(GameSession session) {
        if (current == session) {
            current = null;
        }
    }

    public static void shutdown() {
        if (current != null) {
            current.cleanup("Server stopping");
        }
    }

    /** Returns null on success, otherwise an error message for the player. */
    public static String start(ServerPlayer starter, StartParams p) {
        if (current != null) {
            return "A match is already running.";
        }
        if (!Weapons.isAvailable()) {
            return "TACZ is not loaded.";
        }
        if (BotProfile.byName(p.difficulty()) == null) {
            return "Unknown difficulty (easy, normal, hard, elite): " + p.difficulty();
        }
        ClassRegistry.load(Weapons.get());
        if (ClassRegistry.all().isEmpty()) {
            return "No valid class found (is TACZ's default gun pack installed?).";
        }
        if (p.mode() != StartParams.BATTLE_ROYALE) {
            ClassDefinition cls = ClassRegistry.get(p.classId());
            if (cls == null) {
                return "Unknown class: " + p.classId();
            }
            if (!LoadoutValidator.isValid(cls, p.primaryId())) {
                return "Weapon not allowed for this class: " + p.primaryId();
            }
        }
        try {
            switch (p.mode()) {
                case StartParams.FRONTLINE -> {
                    if (p.size() < 2 || p.size() > 32) {
                        return "Team size must be between 2 and 32.";
                    }
                    if (p.side() < 0 || p.side() >= Team.values().length) {
                        return "Invalid side.";
                    }
                    current = new FrontlineGame(starter, p);
                }
                case StartParams.STANDOFF -> {
                    if (p.format() < 2 || p.format() > 5 || p.size() < 2 || p.size() > 16) {
                        return "Standoff needs 2-5 teams of 2-16.";
                    }
                    current = new StandoffGame(starter, p);
                }
                case StartParams.BATTLE_ROYALE -> {
                    if (p.format() != 1 && p.format() != 2 && p.format() != 4) {
                        return "Battle Royale format must be solo, duo or squad.";
                    }
                    if (p.size() < 8 || p.size() > 100) {
                        return "Battle Royale needs 8-100 participants.";
                    }
                    current = new BattleRoyaleGame(starter, p);
                }
                default -> {
                    return "Unknown mode.";
                }
            }
        } catch (RuntimeException e) {
            current = null;
            FrontLineMod.LOGGER.error("FL match could not be started", e);
            return "Could not start the match: " + e.getMessage();
        }
        return null;
    }
}
