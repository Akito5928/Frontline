package com.frontline.game;

import com.frontline.FrontLineMod;
import com.frontline.bot.BotProfile;
import com.frontline.combat.ArmorModel;
import com.frontline.combat.HealthScale;
import com.frontline.entity.FLBotEntity;
import com.frontline.faction.Faction;
import com.frontline.faction.FactionPicker;
import com.frontline.faction.FactionRegistry;
import com.frontline.loadout.ClassDefinition;
import com.frontline.loadout.ClassRegistry;
import com.frontline.loadout.LoadoutValidator;
import com.frontline.map.MapDefinition;
import com.frontline.map.MapLoader;
import com.frontline.map.ObjectiveDef;
import com.frontline.match.FrontlineConfig;
import com.frontline.match.FrontlineMatch;
import com.frontline.match.MatchResult;
import com.frontline.match.MatchState;
import com.frontline.match.RosterPlanner;
import com.frontline.network.FLNetwork;
import com.frontline.network.HitMarkerPacket;
import com.frontline.network.HudPacket;
import com.frontline.network.KillFeedPacket;
import com.frontline.network.ResultsPacket;
import com.frontline.objective.CapturePoint;
import com.frontline.ping.PingBoard;
import com.frontline.ping.PingType;
import com.frontline.player.DownState;
import com.frontline.player.LifeState;
import com.frontline.player.PlayerLife;
import com.frontline.registry.ModEntities;
import com.frontline.registry.ModItems;
import com.frontline.score.AssistTracker;
import com.frontline.score.ScoreEvent;
import com.frontline.score.ScoreTable;
import com.frontline.spawn.Position;
import com.frontline.spawn.SpawnValidator;
import com.frontline.squad.SquadManager;
import com.frontline.team.Team;
import com.frontline.weapon.Weapons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side glue between Minecraft and the pure Frontline rules (FrontlineMatch).
 * All gameplay decisions happen here on the server. One match at a time.
 */
public final class FrontlineGame {
    private static final String DEFAULT_MAP = "frontline_large";
    private static final int BRIEFING_TICKS = 140;
    private static final int RESULTS_TICKS = 240;
    private static final int HUD_INTERVAL = 10;
    private static final int PING_LIFETIME = 200;
    private static final long NEVER = Long.MIN_VALUE / 2;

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
        return start(starter, team, classId, primaryId, teamSize, difficulty, 0);
    }

    public static String start(ServerPlayer starter, Team team, String classId, String primaryId, int teamSize,
                               String difficulty, int faction) {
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
        try {
            instance = new FrontlineGame(starter, team, classId, primaryId, teamSize, profile, faction);
        } catch (RuntimeException e) {
            instance = null;
            FrontLineMod.LOGGER.error("FL match could not be started", e);
            return "Could not start the match: " + e.getMessage();
        }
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
        final String name;
        UUID entityId;
        String classId;
        String primaryId;
        final PlayerLife life = new PlayerLife();
        ArmorModel armor = ArmorModel.standard(50);
        DownState down;
        int kills;
        int deaths;
        int assists;
        long lastDamagedTick = NEVER;
        long lastAttackTick = NEVER;
        Vec3 originPos;
        GameType originMode;
        ListTag savedInventory;

        Slot(int id, Team team, boolean bot, String name) {
            this.id = id;
            this.team = team;
            this.bot = bot;
            this.name = name;
        }
    }

    private static final class ActivePing {
        final PingBoard.Ping ping;
        int ticksLeft = PING_LIFETIME;

        ActivePing(PingBoard.Ping ping) {
            this.ping = ping;
        }
    }

    private final MinecraftServer server;
    private final ServerLevel level;
    private final MapDefinition map;
    private final ArenaLayout layout;
    private final FrontlineConfig config = FrontlineConfig.defaults();
    private final FrontlineMatch match;
    private final List<Slot> slots = new ArrayList<>();
    private final Map<Integer, Slot> byId = new HashMap<>();
    private final Map<UUID, Slot> byEntity = new HashMap<>();
    private final SquadManager squads = new SquadManager();
    private final PingBoard pingBoard = PingBoard.defaults();
    private final List<ActivePing> activePings = new ArrayList<>();
    private final ScoreTable score = new ScoreTable();
    private final AssistTracker assistTracker = new AssistTracker(200);
    private final boolean friendlyFire = false;
    private final BotProfile profile;
    private final boolean previousNaturalRegen;
    private final boolean previousDaylightCycle;
    private final boolean previousMobSpawning;
    private final Faction attackerFaction;
    private final Faction defenderFaction;
    private int phaseTicks = BRIEFING_TICKS;
    private boolean finishedHandled;
    private long tickCounter;

    private FrontlineGame(ServerPlayer starter, Team team, String classId, String primaryId, int teamSize,
                          BotProfile profile, int factionIndex) {
        this.profile = profile;
        int factionCount = FactionRegistry.all().size();
        Faction own = FactionRegistry.get(factionIndex);
        Faction enemy = FactionRegistry.get(FactionPicker.enemyOf(factionIndex, factionCount));
        this.attackerFaction = team == Team.ATTACKERS ? own : enemy;
        this.defenderFaction = team == Team.ATTACKERS ? enemy : own;
        this.server = starter.getServer();
        this.level = starter.serverLevel();
        this.map = MapLoader.load(DEFAULT_MAP);
        this.layout = new ArenaLayout(map, starter.blockPosition().getX(), starter.blockPosition().getY(),
                starter.blockPosition().getZ());

        List<List<String>> sectorIds = new ArrayList<>();
        for (int s = 0; s < map.sectorCount(); s++) {
            List<String> ids = new ArrayList<>();
            for (ObjectiveDef o : map.objectivesIn(s)) {
                ids.add(o.id());
            }
            sectorIds.add(ids);
        }
        this.match = new FrontlineMatch(config, sectorIds);

        ArenaBuilder.build(level, layout);

        Slot human = addSlot(team, false, starter.getGameProfile().getName());
        human.entityId = starter.getUUID();
        human.classId = classId;
        human.primaryId = primaryId;
        human.originPos = starter.position();
        human.originMode = starter.gameMode.getGameModeForPlayer();
        human.savedInventory = starter.getInventory().save(new ListTag());
        byEntity.put(human.entityId, human);

        ClassDefinition assault = ClassRegistry.get("assault") != null ? ClassRegistry.get("assault")
                : ClassRegistry.all().get(0);
        ClassDefinition medic = ClassRegistry.get("medic");
        for (Team t : Team.values()) {
            int bots = RosterPlanner.botsNeeded(teamSize, t == team ? 1 : 0);
            for (int i = 0; i < bots; i++) {
                Slot s = addSlot(t, true, "BOT-" + slots.size());
                ClassDefinition def = (s.id % 2 == 1 && medic != null) ? medic : assault;
                s.classId = def.id();
                s.primaryId = def.primaries().get(s.id % def.primaries().size());
            }
        }

        this.previousNaturalRegen = level.getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
        level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
        this.previousDaylightCycle = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        this.previousMobSpawning = level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.setDayTime(6000L);

        match.advance(MatchState.SETUP);
        match.advance(MatchState.WAITING);
        match.advance(MatchState.BRIEFING);

        Vec3 p = pickSpawn(human);
        starter.teleportTo(level, p.x, p.y, p.z, layout.spawnYaw(team), 0.0F);
        broadcast(Component.literal("[FL] " + attackerFaction.name() + " (attackers) vs " + defenderFaction.name()
                + " (defenders), " + teamSize + "v" + teamSize + ". You are " + team.name()
                + ". Attackers: clear sector 1, sector 2, then capture HQ. A medic crouches next to a downed ally to revive."));
        FrontLineMod.LOGGER.info("FL match created: {} slots, team size {}", slots.size(), teamSize);
    }

    private Slot addSlot(Team team, boolean bot, String name) {
        Slot s = new Slot(slots.size(), team, bot, name);
        slots.add(s);
        byId.put(s.id, s);
        squads.assign(team, key(s));
        return s;
    }

    private static String key(Slot s) {
        return String.valueOf(s.id);
    }

    private boolean isMedic(Slot s) {
        return "medic".equals(s.classId);
    }

    // ------------------------------------------------------------------ queries used by BOTs

    public boolean isCombatActive() {
        return match.state() == MatchState.ACTIVE;
    }

    public LivingEntity findEnemy(FLBotEntity bot, double range) {
        LivingEntity best = null;
        double bestDist = range * range;
        for (Slot s : slots) {
            if (s.team == bot.team() || s.life.state() == LifeState.DEAD || s.life.state() == LifeState.RESPAWNING
                    || s.life.state() == LifeState.SPECTATING || s.entityId == null) {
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

    /** The nearest not-yet-captured active objective (everyone fights over the sector under attack). */
    public Vec3 destinationFor(FLBotEntity bot) {
        List<ObjectiveDef> defs = activeDefs();
        List<CapturePoint> points = match.activeObjectives();
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < defs.size() && i < points.size(); i++) {
            if (points.get(i).isCaptured()) {
                continue;
            }
            Vec3 p = objectivePos(defs.get(i));
            double d = bot.distanceToSqr(p);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        if (best == null && !defs.isEmpty()) {
            best = objectivePos(defs.get(0));
        }
        if (best == null) {
            return null;
        }
        return best.add((bot.getRandom().nextDouble() - 0.5D) * 6.0D, 0.0D, (bot.getRandom().nextDouble() - 0.5D) * 6.0D);
    }

    /** For medic BOTs: a downed teammate worth running to. */
    public Entity downedAllyFor(FLBotEntity bot) {
        Slot me = byEntity.get(bot.getUUID());
        if (me == null || !isMedic(me)) {
            return null;
        }
        for (Slot o : slots) {
            if (o != me && o.team == me.team && o.life.state() == LifeState.DOWNED && o.entityId != null) {
                Entity e = level.getEntity(o.entityId);
                if (e != null && bot.distanceToSqr(e) <= 40.0D * 40.0D) {
                    return e;
                }
            }
        }
        return null;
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

    private List<ObjectiveDef> activeDefs() {
        return match.activeSector() < map.sectorCount() ? map.objectivesIn(match.activeSector()) : List.of();
    }

    private Vec3 objectivePos(ObjectiveDef o) {
        return new Vec3(layout.objectiveX(o), layout.standY(), layout.objectiveZ(o));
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
        Entity k = source.getEntity();
        Slot killer = k == null ? null : byEntity.get(k.getUUID());
        LifeState state = s.life.state();
        if (state == LifeState.ALIVE) {
            if (!s.bot && victim instanceof ServerPlayer sp && hasAllyMedic(s)) {
                enterDowned(s, sp);
                return true;
            }
            confirmDeath(s, killer);
            return !s.bot;
        }
        if (state == LifeState.DOWNED) {
            confirmDeath(s, killer);
            return !s.bot;
        }
        return !s.bot;
    }

    /** Applies armor, records assists, shows hit markers. Returns the damage that should really be applied. */
    public float onHurt(LivingEntity victim, DamageSource source, float amount) {
        Slot s = byEntity.get(victim.getUUID());
        if (s == null || match.state() != MatchState.ACTIVE) {
            return amount;
        }
        Entity attackerEntity = source.getEntity();
        Slot attacker = attackerEntity == null ? null : byEntity.get(attackerEntity.getUUID());
        s.lastDamagedTick = tickCounter;
        double fl = amount * HealthScale.FL_PER_MC;
        float finalAmount = (float) (s.armor.absorb(fl) / HealthScale.FL_PER_MC);
        if (attacker != null && attacker != s) {
            attacker.lastAttackTick = tickCounter;
            assistTracker.recordDamage(key(s), key(attacker), tickCounter);
            if (attacker.team != s.team && attackerEntity instanceof ServerPlayer asp) {
                boolean kill = victim.getHealth() - finalAmount <= 0.0F;
                FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> asp), new HitMarkerPacket(kill));
            }
        }
        return finalAmount;
    }

    public boolean shouldBlockDamage(LivingEntity victim, DamageSource source) {
        Slot s = byEntity.get(victim.getUUID());
        if (s == null || match.state() != MatchState.ACTIVE) {
            return false;
        }
        LifeState st = s.life.state();
        if (st == LifeState.DEAD || st == LifeState.RESPAWNING || st == LifeState.SPECTATING || s.life.isProtected()) {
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
        Slot s = byEntity.get(playerId);
        if (s != null) {
            removeSlot(s);
        }
        if (slots.stream().noneMatch(x -> !x.bot)) {
            cleanup("All human players left");
        }
    }

    /** Pause menu: a player leaves the match and gets their normal state back. */
    public void leave(ServerPlayer sp) {
        Slot s = byEntity.get(sp.getUUID());
        if (s == null) {
            return;
        }
        restoreHuman(s, sp);
        FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), HudPacket.idle());
        removeSlot(s);
        if (slots.stream().noneMatch(x -> !x.bot)) {
            cleanup("Last human player left");
        }
    }

    private void removeSlot(Slot s) {
        slots.remove(s);
        byId.remove(s.id);
        if (s.entityId != null) {
            byEntity.remove(s.entityId);
        }
        squads.remove(key(s));
    }

    public void handlePing(ServerPlayer sp, byte kind) {
        Slot s = byEntity.get(sp.getUUID());
        if (s == null || match.state() != MatchState.ACTIVE || s.life.state() != LifeState.ALIVE) {
            return;
        }
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getViewVector(1.0F);
        double range = 150.0D;
        BlockHitResult bhr = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, sp));
        double reach = bhr.getType() == HitResult.Type.MISS ? range : eye.distanceTo(bhr.getLocation());
        EntityHitResult ehr = ProjectileUtil.getEntityHitResult(level, sp, eye, eye.add(look.scale(reach)),
                sp.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0D),
                e -> e instanceof LivingEntity && e.isAlive() && e != sp);
        Vec3 pos = ehr != null ? ehr.getLocation() : (bhr.getType() == HitResult.Type.MISS ? null : bhr.getLocation());
        if (pos == null) {
            return;
        }
        PingType type;
        if (kind == 1) {
            type = PingType.DANGER;
        } else if (kind == 2) {
            type = PingType.MOVE;
        } else {
            type = PingType.LOCATION;
            Slot target = ehr == null ? null : byEntity.get(ehr.getEntity().getUUID());
            if (target != null && target.team != s.team) {
                type = PingType.ENEMY;
            } else if (ehr == null) {
                for (ObjectiveDef o : activeDefs()) {
                    Vec3 op = objectivePos(o);
                    double dx = op.x - pos.x;
                    double dz = op.z - pos.z;
                    if (dx * dx + dz * dz <= 12.0D * 12.0D) {
                        type = s.team == Team.ATTACKERS ? PingType.ATTACK : PingType.DEFEND;
                    }
                }
            }
        }
        if (!pingBoard.add(key(s), s.team.ordinal(), type, pos.x, pos.y, pos.z, tickCounter)) {
            return;
        }
        activePings.removeIf(a -> a.ping.owner().equals(key(s)));
        activePings.add(new ActivePing(new PingBoard.Ping(key(s), s.team.ordinal(), type, pos.x, pos.y, pos.z, tickCounter)));
        for (Slot t : slots) {
            if (!t.bot && t.team == s.team) {
                ServerPlayer tp = server.getPlayerList().getPlayer(t.entityId);
                if (tp != null) {
                    tp.sendSystemMessage(Component.literal("[FL] " + s.name + " pinged: " + type.name()));
                    tp.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.6F);
                }
            }
        }
    }

    // ------------------------------------------------------------------ death / down / revive

    private boolean hasAllyMedic(Slot s) {
        for (Slot o : slots) {
            if (o != s && o.team == s.team && o.life.state() == LifeState.ALIVE && isMedic(o)) {
                return true;
            }
        }
        return false;
    }

    private void enterDowned(Slot s, ServerPlayer sp) {
        s.life.down();
        s.down = DownState.frontline();
        sp.setHealth(Math.max(2.0F, sp.getMaxHealth() * 0.25F));
        sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20 * 60, 6, false, false, false));
        sp.addEffect(new MobEffectInstance(MobEffects.JUMP, 20 * 60, 200, false, false, false));
        sp.getInventory().setItem(8, ItemStack.EMPTY);
        sp.getInventory().selected = 8;        // empty hand: a downed player cannot shoot
        sp.sendSystemMessage(Component.literal("[FL] You are down! A medic can revive you by crouching next to you."));
    }

    /** Confirmed death: counters, score, tickets (attackers only) and kill feed. */
    private void confirmDeath(Slot s, Slot killer) {
        s.life.die(config.respawnDelayTicks());
        s.deaths++;
        s.down = null;
        if (killer != null && killer != s) {
            killer.kills++;
            score.add(key(killer), ScoreEvent.KILL);
            Set<String> assisters = assistTracker.assistersOnKill(key(s), key(killer), tickCounter);
            for (String a : assisters) {
                Slot as = byId.get(Integer.parseInt(a));
                if (as != null && as.team != s.team) {
                    as.assists++;
                    score.add(a, ScoreEvent.ASSIST);
                }
            }
        } else {
            assistTracker.assistersOnKill(key(s), "", tickCounter);
        }
        sendKillFeed(killer, s);
        if (s.team == Team.ATTACKERS) {
            match.onAttackerDeath();
        }
        if (s.bot) {
            if (s.entityId != null) {
                byEntity.remove(s.entityId);
            }
            return;
        }
        ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
        if (sp != null) {
            sp.removeAllEffects();
            sp.setHealth(sp.getMaxHealth());
            sp.setGameMode(GameType.SPECTATOR);
        }
    }

    private void tickDowned() {
        for (Slot s : slots) {
            if (s.life.state() != LifeState.DOWNED || s.down == null || s.entityId == null) {
                continue;
            }
            Entity e = level.getEntity(s.entityId);
            if (e == null) {
                continue;
            }
            Slot reviver = findReviver(s, e);
            if (reviver != null) {
                s.down.startRevive();
            }
            DownState.Outcome outcome = s.down.tick(reviver != null);
            if (outcome == DownState.Outcome.REVIVED) {
                s.life.revive();
                if (e instanceof ServerPlayer sp) {
                    sp.removeAllEffects();
                    sp.setHealth((float) (sp.getMaxHealth() * s.down.reviveHealthFraction()));
                    sp.getInventory().selected = 0;
                    sp.sendSystemMessage(Component.literal("[FL] You were revived."));
                }
                if (reviver != null) {
                    score.add(key(reviver), ScoreEvent.REVIVE);
                }
                s.down = null;
            } else if (outcome == DownState.Outcome.BLED_OUT) {
                confirmDeath(s, null);
            }
        }
    }

    /** A living ally medic within 2.5 blocks who is crouching (human) or reviving (BOT) and was not hit lately. */
    private Slot findReviver(Slot downed, Entity downedEntity) {
        for (Slot r : slots) {
            if (r == downed || r.team != downed.team || r.life.state() != LifeState.ALIVE || !isMedic(r) || r.entityId == null) {
                continue;
            }
            Entity re = level.getEntity(r.entityId);
            if (re == null || re.distanceToSqr(downedEntity) > 6.25D || tickCounter - r.lastDamagedTick <= 100) {
                continue;
            }
            boolean input = (re instanceof ServerPlayer rp && rp.isShiftKeyDown())
                    || (re instanceof FLBotEntity rb && rb.tickCount - rb.lastReviveTick <= 3);
            if (input) {
                return r;
            }
        }
        return null;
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
        if (tickCounter % 5 == 0) {
            showPings();
        }
        if (tickCounter % HUD_INTERVAL == 0) {
            sendHud();
        }
    }

    private void deploy() {
        match.advance(MatchState.DEPLOYING);
        for (Slot s : new ArrayList<>(slots)) {
            if (s.bot) {
                spawnBot(s);
            } else {
                spawnHuman(s);
            }
        }
        match.advance(MatchState.ACTIVE);
        broadcast(Component.literal("[FL] Match started!"));
    }

    private void tickActive() {
        for (Slot s : new ArrayList<>(slots)) {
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
        tickDowned();

        List<ObjectiveDef> defs = activeDefs();
        List<int[]> counts = new ArrayList<>();
        List<Slot> attackersInside = new ArrayList<>();
        for (ObjectiveDef o : defs) {
            int[] c = new int[2];
            Vec3 op = objectivePos(o);
            double r = config.captureRadius();
            for (Slot s : slots) {
                if (s.life.state() != LifeState.ALIVE || s.entityId == null) {
                    continue;
                }
                Entity e = level.getEntity(s.entityId);
                if (e == null) {
                    continue;
                }
                double dx = e.getX() - op.x;
                double dz = e.getZ() - op.z;
                if (dx * dx + dz * dz <= r * r && Math.abs(e.getY() - layout.standY()) <= 6.0D) {
                    c[s.team == Team.ATTACKERS ? 0 : 1]++;
                    if (s.team == Team.ATTACKERS) {
                        attackersInside.add(s);
                    }
                }
            }
            counts.add(c);
        }

        int before = match.activeSector();
        match.tick(counts);
        if (match.state() == MatchState.ACTIVE && match.activeSector() > before) {
            for (Slot s : attackersInside) {
                score.add(key(s), ScoreEvent.CAPTURE);
            }
            for (ObjectiveDef cleared : map.objectivesIn(before)) {
                ArenaBuilder.paintPad(level, layout, cleared, true);
            }
            broadcast(Component.literal("[FL] Sector " + (before + 1) + " cleared! Tickets restored, attackers move up."));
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
                                (short) s.kills, (short) s.deaths, (short) s.assists, clampShort(score.total(key(s))),
                                (byte) s.team.ordinal()));
            }
        }
        phaseTicks = RESULTS_TICKS;
    }

    private static short clampShort(int v) {
        return (short) Math.max(0, Math.min(Short.MAX_VALUE, v));
    }

    // ------------------------------------------------------------------ HUD / feed / pings

    private void sendHud() {
        List<CapturePoint> active = match.activeObjectives();
        List<ObjectiveDef> defs = activeDefs();
        List<HudPacket.ObjectiveStatus> objectives = new ArrayList<>();
        for (int i = 0; i < active.size() && i < defs.size(); i++) {
            objectives.add(new HudPacket.ObjectiveStatus(defs.get(i).id(),
                    (byte) Math.round(active.get(i).progress() * 100.0D)));
        }
        for (Slot s : slots) {
            if (s.bot || s.entityId == null) {
                continue;
            }
            ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
            if (sp == null) {
                continue;
            }
            List<HudPacket.SquadEntry> squad = new ArrayList<>();
            SquadManager.Squad sq = squads.squadOf(key(s));
            if (sq != null) {
                for (String m : sq.members()) {
                    Slot ms = byId.get(Integer.parseInt(m));
                    if (ms == null || ms == s) {
                        continue;
                    }
                    int hp = 0;
                    if (ms.entityId != null && level.getEntity(ms.entityId) instanceof LivingEntity le) {
                        hp = HealthScale.toFl(le.getHealth(), le.getMaxHealth());
                    }
                    squad.add(new HudPacket.SquadEntry(ms.name, (byte) hp, (byte) ms.life.state().ordinal(),
                            squads.isLeader(m)));
                }
            }
            int down = 0;
            int revive = 0;
            if (s.down != null) {
                down = s.down.downRemainingTicks();
                revive = s.down.reviveProgressTicks();
            }
            FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new HudPacket(
                    (byte) match.state().ordinal(), (short) match.tickets(), match.remainingTicks(),
                    (byte) Math.min(match.activeSector(), 127), (byte) match.sectorCount(), objectives,
                    (byte) s.team.ordinal(), (short) HealthScale.toFl(sp.getHealth(), sp.getMaxHealth()),
                    (short) s.armor.armor(), (byte) s.life.state().ordinal(),
                    (short) s.life.respawnRemainingTicks(), (short) down, (short) revive,
                    (short) s.kills, (short) s.deaths, (short) s.assists, clampShort(score.total(key(s))), squad,
                    attackerFaction.name(), defenderFaction.name(), 0xFF000000 | attackerFaction.color(),
                    0xFF000000 | defenderFaction.color()));
        }
    }

    private void sendKillFeed(Slot killer, Slot victim) {
        KillFeedPacket packet = new KillFeedPacket(killer == null ? "" : killer.name, victim.name,
                (byte) (killer == null ? 0 : killer.team.ordinal()), (byte) victim.team.ordinal());
        for (Slot s : slots) {
            if (!s.bot && s.entityId != null) {
                ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
                if (sp != null) {
                    FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), packet);
                }
            }
        }
    }

    private static Vector3f pingColor(PingType t) {
        return switch (t) {
            case ENEMY -> new Vector3f(1.0F, 0.2F, 0.2F);
            case MOVE -> new Vector3f(0.3F, 0.6F, 1.0F);
            case DEFEND -> new Vector3f(0.3F, 1.0F, 0.4F);
            case ATTACK -> new Vector3f(1.0F, 0.55F, 0.0F);
            case DANGER -> new Vector3f(1.0F, 1.0F, 0.0F);
            case LOCATION -> new Vector3f(1.0F, 1.0F, 1.0F);
        };
    }

    /** Pings are shown to the team as a column of coloured particles for 10 seconds. */
    private void showPings() {
        activePings.removeIf(a -> (a.ticksLeft -= 5) <= 0);
        for (ActivePing a : activePings) {
            DustParticleOptions dust = new DustParticleOptions(pingColor(a.ping.type()), 2.0F);
            for (Slot t : slots) {
                if (t.bot || t.team.ordinal() != a.ping.team() || t.entityId == null) {
                    continue;
                }
                ServerPlayer tp = server.getPlayerList().getPlayer(t.entityId);
                if (tp == null) {
                    continue;
                }
                for (int i = 0; i < 6; i++) {
                    level.sendParticles(tp, dust, true, a.ping.x(), a.ping.y() + i * 0.5D, a.ping.z(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
                }
            }
        }
    }

    // ------------------------------------------------------------------ spawning

    private void spawnHuman(Slot s) {
        ServerPlayer sp = server.getPlayerList().getPlayer(s.entityId);
        if (sp == null) {
            return;
        }
        ClassDefinition cls = ClassRegistry.get(s.classId);
        s.armor = ArmorModel.standard(cls != null ? cls.armor() : 50);
        s.down = null;
        Vec3 p = pickSpawn(s);
        sp.removeAllEffects();
        sp.setGameMode(GameType.SURVIVAL);
        sp.setHealth(sp.getMaxHealth());
        sp.getFoodData().setFoodLevel(20);
        sp.teleportTo(level, p.x, p.y, p.z, layout.spawnYaw(s.team), 0.0F);
        ResourceLocation primary = ResourceLocation.tryParse(s.primaryId);
        ResourceLocation secondary = cls != null && cls.secondary() != null ? ResourceLocation.tryParse(cls.secondary()) : null;
        if (primary != null) {
            Weapons.get().giveLoadout(sp, primary, secondary);
        }
        if (cls != null && cls.medkits() > 0) {
            sp.getInventory().setItem(6, new ItemStack(ModItems.MEDKIT.get(), cls.medkits()));
        }
    }

    private void spawnBot(Slot s) {
        FLBotEntity bot = ModEntities.BOT.get().create(level);
        if (bot == null) {
            return;
        }
        ClassDefinition cls = ClassRegistry.get(s.classId);
        s.armor = ArmorModel.standard(cls != null ? cls.armor() : 50);
        s.down = null;
        Vec3 p = pickSpawn(s);
        bot.moveTo(p.x, p.y, p.z, layout.spawnYaw(s.team), 0.0F);
        bot.setTeam(s.team, (s.team == Team.ATTACKERS ? attackerFaction : defenderFaction).color());
        bot.setProfile(profile);
        bot.setCustomName(Component.literal(s.name));
        bot.setCustomNameVisible(true);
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

    private boolean standable(double x, double z) {
        BlockPos feet = BlockPos.containing(x, layout.standY(), z);
        return level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above());
    }

    private Vec3 pickSpawn(Slot s) {
        List<Position> enemies = new ArrayList<>();
        for (Slot o : slots) {
            if (o.team != s.team && o.life.state() == LifeState.ALIVE && o.entityId != null) {
                Entity e = level.getEntity(o.entityId);
                if (e != null) {
                    enemies.add(new Position(e.getX(), e.getY(), e.getZ()));
                }
            }
        }
        // Squad leader spawn (only during the match, leader alive and calm)
        SquadManager.Squad sq = squads.squadOf(key(s));
        if (match.state() == MatchState.ACTIVE && sq != null && !squads.isLeader(key(s))) {
            Slot leader = byId.get(Integer.parseInt(sq.leader()));
            if (leader != null && leader.life.state() == LifeState.ALIVE && leader.entityId != null
                    && SpawnValidator.canSpawnOnLeader(true, tickCounter, leader.lastDamagedTick, leader.lastAttackTick,
                    config.squadSpawnQuietTicks())) {
                Entity le = level.getEntity(leader.entityId);
                if (le != null) {
                    for (int i = 0; i < 8; i++) {
                        double x = le.getX() + (level.random.nextDouble() - 0.5D) * 6.0D;
                        double z = le.getZ() + (level.random.nextDouble() - 0.5D) * 6.0D;
                        if (standable(x, z) && SpawnValidator.isSafe(new Position(x, layout.standY(), z), enemies,
                                config.spawnDangerRadius())) {
                            return new Vec3(x, layout.standY(), z);
                        }
                    }
                }
            }
        }
        double baseX = layout.spawnX(s.team, Math.min(match.activeSector(), map.sectorCount() - 1));
        double baseZ = layout.centerZ();
        for (int i = 0; i < 30; i++) {
            double x = baseX + (level.random.nextDouble() - 0.5D) * 6.0D;
            double z = baseZ + (level.random.nextDouble() - 0.5D) * 30.0D;
            if (standable(x, z) && SpawnValidator.isSafe(new Position(x, layout.standY(), z), enemies,
                    config.spawnDangerRadius())) {
                return new Vec3(x, layout.standY(), z);
            }
        }
        return new Vec3(baseX, layout.standY(), baseZ);
    }

    // ------------------------------------------------------------------ cleanup

    private void restoreHuman(Slot s, ServerPlayer sp) {
        sp.removeAllEffects();
        sp.setGameMode(s.originMode);
        sp.getInventory().clearContent();
        if (s.savedInventory != null) {
            sp.getInventory().load(s.savedInventory);
        }
        sp.setHealth(sp.getMaxHealth());
        sp.teleportTo(level, s.originPos.x, s.originPos.y, s.originPos.z, sp.getYRot(), sp.getXRot());
    }

    private void cleanup(String reason) {
        FrontLineMod.LOGGER.info("FL match cleanup: {}", reason);
        for (Slot s : new ArrayList<>(slots)) {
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
                restoreHuman(s, sp);
                FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), HudPacket.idle());
            }
        }
        level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(previousNaturalRegen, server);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(previousDaylightCycle, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(previousMobSpawning, server);
        if (match.state() != MatchState.CLEANUP) {
            match.advance(MatchState.CLEANUP);
        }
        match.advance(MatchState.IDLE);
        slots.clear();
        byId.clear();
        byEntity.clear();
        activePings.clear();
        instance = null;
    }

    private void broadcast(Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }
}
