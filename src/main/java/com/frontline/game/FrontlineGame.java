package com.frontline.game;

import com.frontline.FrontLineMod;
import com.frontline.bot.BotProfile;
import com.frontline.entity.FLBotEntity;
import com.frontline.loadout.ClassDefinition;
import com.frontline.loadout.ClassRegistry;
import com.frontline.loadout.LoadoutValidator;
import com.frontline.match.FrontlineConfig;
import com.frontline.match.FrontlineMatch;
import com.frontline.match.MatchResult;
import com.frontline.match.MatchState;
import com.frontline.match.RosterPlanner;
import com.frontline.network.FLNetwork;
import com.frontline.network.HudPacket;
import com.frontline.network.ResultsPacket;
import com.frontline.objective.CapturePoint;
import com.frontline.player.LifeState;
import com.frontline.player.PlayerLife;
import com.frontline.registry.ModEntities;
import com.frontline.spawn.Position;
import com.frontline.spawn.SpawnValidator;
import com.frontline.team.Team;
import com.frontline.weapon.Weapons;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side glue between Minecraft and the pure Frontline rules (FrontlineMatch).
 * All gameplay decisions happen here on the server. One match at a time.
 */
public final class FrontlineGame {
    private static final int BRIEFING_TICKS = 100;
    private static final int RESULTS_TICKS = 200;
    private static final int HUD_INTERVAL = 10;

    private static FrontlineGame instance;

    public static FrontlineGame get() {
        return instance;
    }

    /** Returns null on success, otherwise an error message for the player. */
    public static String start(ServerPlayer starter, Team team, String classId, String primaryId, int teamSize) {
        return start(starter, team, classId, primaryId, teamSize, "normal");
    }

    public static String start(ServerPlayer starter, Team team, String classId, String primaryId, int teamSize,
                               String difficulty) {
        BotProfile profile = BotProfile.byName(difficulty);
        if (profile == null) {
            return "Unknown difficulty (use easy, normal or hard): " + difficulty;
        }
        if (instance != null) {
            return "A match is already running.";
        }
        if (!Weapons.isAvailable()) {
            return "TACZ is not loaded.";
        }
        if (teamSize < 2 || teamSize > 8) {
            return "Team size must be between 2 and 8.";
        }
        ClassRegistry.load(Weapons.get());
        ClassDefinition cls = ClassRegistry.get(classId);
        if (cls == null) {
            return "Unknown class: " + classId;
        }
        if (!LoadoutValidator.isValid(cls, primaryId)) {
            return "Weapon not allowed for this class: " + primaryId;
        }
        instance = new FrontlineGame(starter, team, classId, primaryId, teamSize, profile);
        return null;
    }

    public static void shutdown() {
        if (instance != null) {
            instance.cleanup("Server stopping");
        }
    }

    private static final class Slot {
        final int id;
        final Team team;
        final boolean bot;
        UUID entityId;
        String classId;
        String primaryId;
        final PlayerLife life = new PlayerLife();
        int kills;
        int deaths;
        Vec3 originPos;
        GameType originMode;
        ListTag savedInventory;

        Slot(int id, Team team, boolean bot) {
            this.id = id;
            this.team = team;
            this.bot = bot;
        }
    }

    private final MinecraftServer server;
    private final ServerLevel level;
    private final ArenaLayout layout;
    private final FrontlineConfig config = FrontlineConfig.defaults();
    private final FrontlineMatch match;
    private final List<Slot> slots = new ArrayList<>();
    private final Map<UUID, Slot> byEntity = new HashMap<>();
    private final boolean friendlyFire = false;
    private final BotProfile profile;
    private int phaseTicks = BRIEFING_TICKS;
    private boolean finishedHandled;
    private int tickCounter;

    private FrontlineGame(ServerPlayer starter, Team team, String classId, String primaryId, int teamSize,
                           BotProfile profile) {
        this.profile = profile;
        this.server = starter.getServer();
        this.level = starter.serverLevel();
        this.layout = new ArenaLayout(starter.blockPosition().getX(), starter.blockPosition().getY(),
                starter.blockPosition().getZ());
        this.match = new FrontlineMatch(config, List.of("A", "B", "C"));

        ArenaBuilder.build(level, layout);

        Slot human = new Slot(0, team, false);
        human.entityId = starter.getUUID();
        human.classId = classId;
        human.primaryId = primaryId;
        human.originPos = starter.position();
        human.originMode = starter.gameMode.getGameModeForPlayer();
        human.savedInventory = starter.getInventory().save(new ListTag());
        slots.add(human);
        byEntity.put(human.entityId, human);

        ClassDefinition botClass = ClassRegistry.get("assault") != null ? ClassRegistry.get("assault")
                : ClassRegistry.all().get(0);
        int nextId = 1;
        for (Team t : Team.values()) {
            int humans = t == team ? 1 : 0;
            int bots = RosterPlanner.botsNeeded(teamSize, humans);
            for (int i = 0; i < bots; i++) {
                Slot s = new Slot(nextId++, t, true);
                s.classId = botClass.id();
                s.primaryId = botClass.primaries().get(s.id % botClass.primaries().size());
                slots.add(s);
            }
        }

        match.advance(MatchState.SETUP);
        match.advance(MatchState.WAITING);
        match.advance(MatchState.BRIEFING);

        Vec3 p = pickSpawn(team);
        starter.teleportTo(level, p.x, p.y, p.z, layout.spawnYaw(team), 0.0F);
        broadcast(Component.literal("[FL] Frontline: " + teamSize + "v" + teamSize + " - briefing, deployment in 5 seconds. "
                + "You are " + team.name() + "."));
        FrontLineMod.LOGGER.info("FL match created: {} slots, team size {}", slots.size(), teamSize);
    }

    // ------------------------------------------------------------------ queries used by BOTs

    public boolean isCombatActive() {
        return match.state() == MatchState.ACTIVE;
    }

    public LivingEntity findEnemy(FLBotEntity bot, double range) {
        LivingEntity best = null;
        double bestDist = range * range;
        for (Slot s : slots) {
            if (s.team == bot.team() || s.life.state() != LifeState.ALIVE || s.entityId == null) {
                continue;
            }
            Entity e = level.getEntity(s.entityId);
            if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            double d = bot.distanceToSqr(living);
            if (d < bestDist && bot.hasLineOfSight(living)) {
                bestDist = d;
                best = living;
            }
        }
        return best;
    }

    public Vec3 destinationFor(FLBotEntity bot) {
        CapturePoint active = match.activeObjective();
        if (active == null) {
            return null;
        }
        int idx = match.objectives().indexOf(active);
        double ox = layout.objectiveCenterX(idx) + (bot.getRandom().nextDouble() - 0.5D) * 6.0D;
        double oz = layout.centerZ() + (bot.getRandom().nextDouble() - 0.5D) * 6.0D;
        return new Vec3(ox, layout.standY(), oz);
    }

    public void reequip(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s != null) {
            ResourceLocation id = ResourceLocation.tryParse(s.primaryId);
            if (id != null) {
                Weapons.get().equip(bot, id);
            }
        }
    }

    // ------------------------------------------------------------------ events from Forge

    /** Returns true if the death must be cancelled (human players are handled by FL). */
    public boolean onDeath(LivingEntity victim, DamageSource source) {
        if (match.state() != MatchState.ACTIVE) {
            return false;
        }
        Slot s = byEntity.get(victim.getUUID());
        if (s == null) {
            return false;
        }
        if (s.life.state() != LifeState.ALIVE) {
            return !s.bot;
        }
        s.life.die(config.respawnDelayTicks());
        s.deaths++;
        Entity killer = source.getEntity();
        Slot ks = killer == null ? null : byEntity.get(killer.getUUID());
        if (ks != null && ks != s) {
            ks.kills++;
        }
        if (s.team == Team.ATTACKERS) {
            match.onAttackerDeath();
        }
        if (s.bot) {
            byEntity.remove(victim.getUUID());
            return false;
        }
        if (victim instanceof ServerPlayer sp) {
            sp.setHealth(sp.getMaxHealth());
            sp.setGameMode(GameType.SPECTATOR);
        }
        return true;
    }

    public boolean shouldBlockDamage(LivingEntity victim, DamageSource source) {
        Slot s = byEntity.get(victim.getUUID());
        if (s == null || match.state() != MatchState.ACTIVE) {
            return false;
        }
        if (s.life.state() != LifeState.ALIVE || s.life.isProtected()) {
            return true;
        }
        Entity attacker = source.getEntity();
        Slot as = attacker == null ? null : byEntity.get(attacker.getUUID());
        if (as != null && as != s && as.team == s.team && !friendlyFire) {
            return true;
        }
        if (as != null) {
            as.life.onFiredOrDamaged();
        }
        s.life.onFiredOrDamaged();
        return false;
    }

    public void onLogout(UUID playerId) {
        Slot s = byEntity.remove(playerId);
        if (s != null) {
            slots.remove(s);
        }
        boolean anyHuman = slots.stream().anyMatch(x -> !x.bot);
        if (!anyHuman) {
            cleanup("All human players left");
        }
    }

    // ------------------------------------------------------------------ tick

    public void tick() {
        tickCounter++;
        MatchState state = match.state();
        if (state == MatchState.BRIEFING) {
            if (--phaseTicks <= 0) {
                deploy();
            }
        } else if (state == MatchState.ACTIVE) {
            tickActive();
        } else if (state == MatchState.RESULTS) {
            if (!finishedHandled) {
                onFinished();
            }
            if (--phaseTicks <= 0) {
                cleanup("Match finished");
                return;
            }
        }
        if (tickCounter % HUD_INTERVAL == 0) {
            sendHud();
        }
    }

    private void deploy() {
        match.advance(MatchState.DEPLOYING);
        for (Slot s : slots) {
            if (s.bot) {
                spawnBot(s);
            } else {
                spawnHuman(s);
            }
        }
        match.advance(MatchState.ACTIVE);
        broadcast(Component.literal("[FL] Match started! Attackers: capture A, B, C in order."));
    }

    private void tickActive() {
        for (Slot s : slots) {
            s.life.tick();
            if (s.life.state() == LifeState.RESPAWNING) {
                if (s.bot) {
                    spawnBot(s);
                } else {
                    spawnHuman(s);
                }
                s.life.respawn(config.spawnProtectionTicks());
            }
        }

        int attackers = 0;
        int defenders = 0;
        CapturePoint active = match.activeObjective();
        if (active != null) {
            int idx = match.objectives().indexOf(active);
            double cx = layout.objectiveCenterX(idx);
            double cz = layout.centerZ();
            double r = active.radius();
            for (Slot s : slots) {
                if (s.life.state() != LifeState.ALIVE || s.entityId == null) {
                    continue;
                }
                Entity e = level.getEntity(s.entityId);
                if (e == null) {
                    continue;
                }
                double dx = e.getX() - cx;
                double dz = e.getZ() - cz;
                if (dx * dx + dz * dz <= r * r && Math.abs(e.getY() - layout.standY()) <= 6.0D) {
                    if (s.team == Team.ATTACKERS) {
                        attackers++;
                    } else {
                        defenders++;
                    }
                }
            }
        }
        int before = match.objectives().indexOf(active);
        match.tick(attackers, defenders);
        CapturePoint after = match.activeObjective();
        if (match.state() == MatchState.ACTIVE && after != active && active != null) {
            broadcast(Component.literal("[FL] Objective " + active.id() + " captured! Tickets restored."));
        }
    }

    private void onFinished() {
        finishedHandled = true;
        MatchResult r = match.result();
        broadcast(Component.literal("[FL] " + r.outcome() + " (" + r.reason() + ")"));
        for (Slot s : slots) {
            if (s.bot) {
                continue;
            }
            ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
            if (sp != null) {
                FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp),
                        new ResultsPacket((byte) r.outcome().ordinal(), (byte) r.reason().ordinal(),
                                (short) s.kills, (short) s.deaths, (byte) s.team.ordinal()));
            }
        }
        phaseTicks = RESULTS_TICKS;
    }

    private void sendHud() {
        CapturePoint active = match.activeObjective();
        int idx = active == null ? match.objectives().size() : match.objectives().indexOf(active);
        int pct = active == null ? 100 : (int) Math.round(active.progress() * 100.0D);
        for (Slot s : slots) {
            if (s.bot) {
                continue;
            }
            ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
            if (sp == null) {
                continue;
            }
            FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new HudPacket(
                    (byte) match.state().ordinal(), (short) match.tickets(), match.remainingTicks(),
                    (byte) idx, (byte) match.objectives().size(), (byte) pct, (byte) s.team.ordinal(),
                    (short) s.life.respawnRemainingTicks(), (short) s.kills, (short) s.deaths));
        }
    }

    // ------------------------------------------------------------------ spawning

    private void spawnHuman(Slot s) {
        ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
        if (sp == null) {
            return;
        }
        Vec3 p = pickSpawn(s.team);
        sp.setGameMode(GameType.SURVIVAL);
        sp.setHealth(sp.getMaxHealth());
        sp.getFoodData().setFoodLevel(20);
        sp.teleportTo(level, p.x, p.y, p.z, layout.spawnYaw(s.team), 0.0F);
        ClassDefinition cls = ClassRegistry.get(s.classId);
        ResourceLocation primary = ResourceLocation.tryParse(s.primaryId);
        ResourceLocation secondary = cls != null && cls.secondary() != null ? ResourceLocation.tryParse(cls.secondary()) : null;
        if (primary != null) {
            Weapons.get().giveLoadout(sp, primary, secondary);
        }
    }

    private void spawnBot(Slot s) {
        FLBotEntity bot = ModEntities.BOT.get().create(level);
        if (bot == null) {
            return;
        }
        Vec3 p = pickSpawn(s.team);
        bot.moveTo(p.x, p.y, p.z, layout.spawnYaw(s.team), 0.0F);
        bot.setTeam(s.team);
        bot.setProfile(profile);
        level.addFreshEntity(bot);
        ResourceLocation id = ResourceLocation.tryParse(s.primaryId);
        if (id != null) {
            Weapons.get().equip(bot, id);
        }
        if (s.entityId != null) {
            byEntity.remove(s.entityId);
        }
        s.entityId = bot.getUUID();
        byEntity.put(s.entityId, s);
    }

    private Vec3 pickSpawn(Team team) {
        List<Position> enemies = new ArrayList<>();
        for (Slot s : slots) {
            if (s.team != team && s.life.state() == LifeState.ALIVE && s.entityId != null) {
                Entity e = level.getEntity(s.entityId);
                if (e != null) {
                    enemies.add(new Position(e.getX(), e.getY(), e.getZ()));
                }
            }
        }
        double baseX = layout.spawnCenterX(team);
        if (team == Team.ATTACKERS) {
            CapturePoint active = match.activeObjective();
            int captured = active == null ? match.objectives().size() : match.objectives().indexOf(active);
            if (captured > 0) {
                baseX = layout.forwardSpawnX(captured);   // forward spawn at the last captured objective
            }
        }
        double baseZ = layout.centerZ();
        Vec3 fallback = new Vec3(baseX, layout.standY(), baseZ);
        for (int i = 0; i < 16; i++) {
            double x = baseX + (level.random.nextDouble() - 0.5D) * 6.0D;
            double z = baseZ + (level.random.nextDouble() - 0.5D) * 24.0D;
            Position candidate = new Position(x, layout.standY(), z);
            if (SpawnValidator.isSafe(candidate, enemies, config.spawnDangerRadius())) {
                return new Vec3(x, layout.standY(), z);
            }
        }
        return fallback;
    }

    // ------------------------------------------------------------------ cleanup

    private void cleanup(String reason) {
        FrontLineMod.LOGGER.info("FL match cleanup: {}", reason);
        for (Slot s : slots) {
            if (s.bot) {
                if (s.entityId != null) {
                    Entity e = level.getEntity(s.entityId);
                    if (e != null) {
                        e.discard();
                    }
                }
                continue;
            }
            ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
            if (sp != null) {
                sp.setGameMode(s.originMode);
                sp.getInventory().clearContent();
                if (s.savedInventory != null) {
                    sp.getInventory().load(s.savedInventory);
                }
                sp.setHealth(sp.getMaxHealth());
                sp.teleportTo(level, s.originPos.x, s.originPos.y, s.originPos.z, sp.getYRot(), sp.getXRot());
            }
        }
        // Make sure the HUD disappears on clients.
        for (Slot s : slots) {
            if (!s.bot) {
                ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
                if (sp != null) {
                    FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new HudPacket(
                            (byte) MatchState.IDLE.ordinal(), (short) 0, 0, (byte) 0, (byte) 0, (byte) 0,
                            (byte) 0, (short) 0, (short) 0, (short) 0));
                }
            }
        }
        if (match.state() != MatchState.CLEANUP) {
            match.advance(MatchState.CLEANUP);
        }
        match.advance(MatchState.IDLE);
        slots.clear();
        byEntity.clear();
        instance = null;
    }

    private void broadcast(Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }
}
