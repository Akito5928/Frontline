package com.frontline.game;

import com.frontline.FrontLineMod;
import com.frontline.bot.AiLod;
import com.frontline.bot.BotProfile;
import com.frontline.bot.TickProfiler;
import com.frontline.combat.ArmorModel;
import com.frontline.combat.HealthScale;
import com.frontline.entity.FLBotEntity;
import com.frontline.loadout.ClassDefinition;
import com.frontline.loadout.ClassRegistry;
import com.frontline.match.FrontlineConfig;
import com.frontline.match.MatchState;
import com.frontline.match.MatchStateMachine;
import com.frontline.network.FLNetwork;
import com.frontline.network.HitMarkerPacket;
import com.frontline.network.HudPacket;
import com.frontline.network.KillFeedPacket;
import com.frontline.network.ResultsPacket;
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
import com.frontline.weapon.Weapons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
 * Everything the game modes share: slots (humans and BOTs), squads, deploy/respawn, down and revive, pings and squad
 * orders, spotting, gunfire awareness, deployables, BOT replacement for leaving/joining players, HUD and kill feed,
 * BOT scheduling (LOD) and profiling. Modes add their own rules on top (see FrontlineGame, StandoffGame, BattleRoyaleGame).
 * All gameplay decisions happen here on the server.
 */
public abstract class MatchSession implements GameSession {
    protected static final long NEVER = Long.MIN_VALUE / 2;
    protected static final int BRIEFING_TICKS = 140;
    protected static final int RESULTS_TICKS = 240;
    private static final int HUD_INTERVAL = 10;
    private static final int PING_LIFETIME = 200;
    private static final int SPOT_LIFETIME = 300;
    private static final int BOT_TAKEOVER_TICKS = 100;          // 5 s after a player left
    private static final double GUNFIRE_RADIUS = 45.0D;

    /** One combatant: a human player or a BOT. Fields are shared with the mode classes of this package. */
    protected static final class Slot {
        final int id;
        int team;
        boolean bot;
        String name;
        UUID entityId;
        String classId;
        String primaryId;
        List<String> attachments = List.of();
        final PlayerLife life = new PlayerLife();
        ArmorModel armor = ArmorModel.standard(0);
        DownState down;
        int kills;
        int deaths;
        int assists;
        long lastDamagedTick = NEVER;
        long lastAttackTick = NEVER;
        long lastResupplyTick = NEVER;
        int lastAmmo = -1;
        Vec3 originPos;
        GameType originMode;
        ListTag savedInventory;
        Vec3 lastPos;
        boolean disconnected;
        long botTakeoverTick;
        int placement;
        int botMedkits = 2;

        Slot(int id, int team, boolean bot, String name) {
            this.id = id;
            this.team = team;
            this.bot = bot;
            this.name = name;
        }
    }

    protected record HudExtra(byte mode, int remainingTicks, List<HudPacket.InfoLine> info,
                              List<HudPacket.ObjectiveStatus> objectives, List<HudPacket.Marker> markers,
                              String leftName, String rightName, int leftColor, int rightColor) {}

    protected record ResultInfo(int result, String reasonKey, int placement, String winnerName) {}

    private record Spotted(UUID id, Vec3 pos, long tick) {}

    private record SquadOrder(PingType type, Vec3 pos, long until) {}

    private static final class ActivePing {
        final PingBoard.Ping ping;
        int ticksLeft = PING_LIFETIME;

        ActivePing(PingBoard.Ping ping) {
            this.ping = ping;
        }
    }

    private static final class Placed {
        final DeployableType type;
        final int owner;
        final int team;
        final List<BlockPos> blocks = new ArrayList<>();
        final long expireTick;
        int charges;
        Vec3 center = Vec3.ZERO;
        long lastEffectTick;

        Placed(DeployableType type, int owner, int team, long expireTick) {
            this.type = type;
            this.owner = owner;
            this.team = team;
            this.expireTick = expireTick;
            this.charges = type.charges();
        }
    }

    /** Inventory of a player who left mid-match, restored when they come back (and are not in the match). */
    private record SavedState(ListTag inventory, GameType mode) {}

    private static final Map<UUID, SavedState> ABANDONED = new HashMap<>();

    protected final MinecraftServer server;
    protected final ServerLevel level;
    protected final StartParams params;
    protected final BotProfile profile;
    protected final FrontlineConfig config = FrontlineConfig.defaults();
    protected final List<Slot> slots = new ArrayList<>();
    protected final Map<Integer, Slot> byId = new HashMap<>();
    protected final Map<UUID, Slot> byEntity = new HashMap<>();
    protected final SquadManager squads = new SquadManager();
    protected final ScoreTable score = new ScoreTable();
    protected final TickProfiler profilerData = new TickProfiler();
    protected long tickCounter;
    protected int phaseTicks = BRIEFING_TICKS;
    protected boolean finishedHandled;

    private final MatchStateMachine ownState = new MatchStateMachine();
    private final PingBoard pingBoard = PingBoard.defaults();
    private final List<ActivePing> activePings = new ArrayList<>();
    private final Map<Integer, SquadOrder> squadOrders = new HashMap<>();
    private final AssistTracker assistTracker = new AssistTracker(200);
    private final Map<Integer, List<Spotted>> spotted = new HashMap<>();
    private final List<Placed> deployables = new ArrayList<>();
    private final List<UUID> pendingJoins = new ArrayList<>();
    private final Map<UUID, Slot> disconnectedByPlayer = new HashMap<>();
    private final Map<Integer, Double> humanDistance = new HashMap<>();
    private boolean prevRegen;
    private boolean prevDaylight;
    private boolean prevMobSpawning;
    private boolean begun;

    protected MatchSession(ServerPlayer starter, StartParams params) {
        this.server = starter.getServer();
        this.level = starter.serverLevel();
        this.params = params;
        BotProfile p = BotProfile.byName(params.difficulty());
        this.profile = p == null ? BotProfile.normal() : p;
    }

    // ------------------------------------------------------------------ hooks for the modes

    protected MatchState state() {
        return ownState.current();
    }

    protected void advance(MatchState to) {
        ownState.transition(to);
    }

    protected abstract int teamCount();

    protected abstract String teamName(int team);

    /** 0xRRGGBB */
    protected abstract int teamColor(int team);

    protected abstract Vec3 pickSpawn(Slot s);

    protected abstract float spawnYaw(Slot s);

    protected abstract void tickMode();

    protected abstract HudExtra hudExtra(Slot s);

    protected abstract ResultInfo resultFor(Slot s);

    protected abstract Vec3 modeDestination(FLBotEntity bot, Slot s);

    protected void onDeployed() {
    }

    protected void afterSpawn(Slot s) {
    }

    protected void onCleanup() {
    }

    protected int respawnDelay() {
        return config.respawnDelayTicks();
    }

    protected boolean canDown(Slot s) {
        return false;
    }

    protected DownState newDownState() {
        return DownState.frontline();
    }

    protected boolean canRevive(Slot reviver) {
        return "medic".equals(reviver.classId);
    }

    protected void onConfirmedDeath(Slot victim, Slot killer) {
    }

    protected void onRevived(Slot s) {
    }

    /** A human just went down (Battle Royale tracks this in its own match model). */
    protected void onDowned(Slot s) {
    }

    protected boolean allowLateJoin() {
        return true;
    }

    protected boolean allowDeployables() {
        return true;
    }

    protected boolean friendlyFire() {
        return false;
    }

    protected int initialArmor(Slot s) {
        ClassDefinition cls = ClassRegistry.get(s.classId);
        return cls == null ? 0 : cls.armor();
    }

    /** Default: the class loadout (weapons, attachments, medkits, gadgets). Battle Royale overrides this. */
    protected void giveLoadout(Slot s, ServerPlayer sp) {
        ClassDefinition cls = ClassRegistry.get(s.classId);
        ResourceLocation primary = ResourceLocation.tryParse(s.primaryId == null ? "" : s.primaryId);
        if (cls == null || primary == null) {
            return;
        }
        ResourceLocation secondary = cls.secondary() == null ? null : ResourceLocation.tryParse(cls.secondary());
        Weapons.get().giveLoadout(sp, primary, secondary, s.attachments);
        if (cls.medkits() > 0) {
            sp.getInventory().setItem(6, new ItemStack(ModItems.MEDKIT.get(), cls.medkits()));
        }
        int slot = 7;
        for (Map.Entry<String, Integer> g : cls.gadgets().entrySet()) {
            Item item = gadgetItem(g.getKey());
            if (item != null && g.getValue() > 0) {
                int target = slot <= 7 ? slot : 9 + (slot - 8);
                sp.getInventory().setItem(target, new ItemStack(item, g.getValue()));
                slot++;
            }
        }
    }

    private static Item gadgetItem(String key) {
        return switch (key) {
            case "ammo_box" -> ModItems.AMMO_BOX.get();
            case "sandbags" -> ModItems.SANDBAGS.get();
            case "barricade" -> ModItems.BARRICADE.get();
            case "med_station" -> ModItems.MED_STATION.get();
            case "armor_plate" -> ModItems.ARMOR_PLATE.get();
            case "binoculars" -> Items.SPYGLASS;
            default -> null;
        };
    }

    // ------------------------------------------------------------------ setup helpers (used by the mode constructors)

    protected Slot addSlot(int team, boolean bot, String name) {
        Slot s = new Slot(slots.size(), team, bot, name);
        slots.add(s);
        byId.put(s.id, s);
        squads.assign(team, squadKey(s));
        return s;
    }

    protected Slot addHuman(ServerPlayer sp, int team, String classId, String primaryId, List<String> attachments) {
        Slot s = addSlot(team, false, sp.getGameProfile().getName());
        s.entityId = sp.getUUID();
        s.classId = classId;
        s.primaryId = primaryId;
        s.attachments = attachments;
        s.originPos = sp.position();
        s.originMode = sp.gameMode.getGameModeForPlayer();
        s.savedInventory = sp.getInventory().save(new ListTag());
        byEntity.put(s.entityId, s);
        return s;
    }

    /** Fills a BOT slot with a class: a mix of Assault, Medic, Support and Recon (whatever TACZ provides). */
    protected Slot addBot(int team) {
        Slot s = addSlot(team, true, "BOT-" + slots.size());
        String[] mix = {"assault", "medic", "assault", "support", "assault", "medic", "assault", "recon"};
        ClassDefinition def = ClassRegistry.get(mix[s.id % mix.length]);
        if (def == null) {
            def = ClassRegistry.get("assault") != null ? ClassRegistry.get("assault") : ClassRegistry.all().get(0);
        }
        s.classId = def.id();
        List<String> pool = def.botPrimaries();
        s.primaryId = pool.get(s.id % pool.size());
        s.botMedkits = def.medkits();
        return s;
    }

    protected static String squadKey(Slot s) {
        return String.valueOf(s.id);
    }

    /** Call at the end of the mode constructor: world rules, briefing state. */
    protected void begin() {
        prevRegen = level.getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
        prevDaylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        prevMobSpawning = level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
        level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.setDayTime(6000L);
        advance(MatchState.SETUP);
        advance(MatchState.WAITING);
        advance(MatchState.BRIEFING);
        begun = true;
    }

    protected final void broadcast(Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    protected final ServerPlayer playerOf(Slot s) {
        return s.bot || s.disconnected || s.entityId == null ? null : server.getPlayerList().getPlayer(s.entityId);
    }

    protected final Entity entityOf(Slot s) {
        return s.entityId == null ? null : level.getEntity(s.entityId);
    }

    protected final List<Slot> humans() {
        List<Slot> r = new ArrayList<>();
        for (Slot s : slots) {
            if (!s.bot && !s.disconnected) {
                r.add(s);
            }
        }
        return r;
    }

    protected final boolean isAlive(Slot s) {
        return s.life.state() == LifeState.ALIVE;
    }

    protected final boolean isOut(Slot s) {
        LifeState st = s.life.state();
        return st == LifeState.DEAD || st == LifeState.RESPAWNING || st == LifeState.SPECTATING;
    }

    protected final boolean enemies(Slot a, Slot b) {
        return a.team != b.team;
    }

    // ------------------------------------------------------------------ GameSession: lifecycle

    @Override
    public final void tick() {
        if (!begun) {
            return;
        }
        tickCounter++;
        MatchState st = state();
        if (st == MatchState.BRIEFING) {
            if (--phaseTicks <= 0) {
                deploy();
            }
        } else if (st == MatchState.ACTIVE) {
            tickActiveCommon();
            tickMode();
        } else if (st == MatchState.RESULTS) {
            if (!finishedHandled) {
                onFinishedCommon();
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
        if (tickCounter % 600 == 0 && profilerData.samples("bot_tick") > 0) {
            FrontLineMod.LOGGER.info("FL_AI_PROFILE bots={} avgBotTickMs={} perceptionMs={} navigationMs={} decisionMs={}",
                    slots.stream().filter(x -> x.bot).count(),
                    String.format("%.4f", profilerData.averageMillis("bot_tick")),
                    String.format("%.4f", profilerData.averageMillis("perception")),
                    String.format("%.4f", profilerData.averageMillis("navigation")),
                    String.format("%.4f", profilerData.averageMillis("decision")));
            profilerData.reset();
        }
    }

    private void deploy() {
        advance(MatchState.DEPLOYING);
        for (Slot s : new ArrayList<>(slots)) {
            spawnSlot(s);
        }
        advance(MatchState.ACTIVE);
        onDeployed();
    }

    private void tickActiveCommon() {
        for (Slot s : new ArrayList<>(slots)) {
            s.life.tick();
            if (s.life.state() == LifeState.RESPAWNING && !s.disconnected) {
                spawnSlot(s);
                s.life.respawn(config.spawnProtectionTicks());
            }
        }
        tickDowned();
        tickDisconnects();
        tickJoins();
        if (tickCounter % 20 == 0) {
            refreshHumanDistances();
        }
        tickGunfireAndSpotting();
        tickDeployables();
        squadOrders.values().removeIf(o -> o.until < tickCounter);
        for (List<Spotted> list : spotted.values()) {
            list.removeIf(sp -> tickCounter - sp.tick() > SPOT_LIFETIME);
        }
    }

    @Override
    public boolean isCombatActive() {
        return state() == MatchState.ACTIVE;
    }

    @Override
    public long gameTick() {
        return tickCounter;
    }

    @Override
    public TickProfiler profiler() {
        return profilerData;
    }

    @Override
    public boolean isParticipant(UUID entityId) {
        return byEntity.containsKey(entityId);
    }

    protected void onFinishedCommon() {
        finishedHandled = true;
        for (Slot s : humans()) {
            ServerPlayer sp = playerOf(s);
            if (sp == null) {
                continue;
            }
            ResultInfo r = resultFor(s);
            FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new ResultsPacket(
                    (byte) modeId(), (byte) r.result(), r.reasonKey(), clampShort(s.kills), clampShort(s.deaths),
                    clampShort(s.assists), clampShort(score.total(squadKey(s))), (short) r.placement(), r.winnerName()));
        }
        phaseTicks = RESULTS_TICKS;
    }

    protected static short clampShort(int v) {
        return (short) Math.max(0, Math.min(Short.MAX_VALUE, v));
    }

    @Override
    public void cleanup(String reason) {
        FrontLineMod.LOGGER.info("FL match cleanup: {}", reason);
        for (Slot s : new ArrayList<>(slots)) {
            if (s.bot) {
                Entity e = entityOf(s);
                if (e != null) {
                    e.discard();
                }
                continue;
            }
            ServerPlayer sp = playerOf(s);
            if (sp != null) {
                restoreHuman(s, sp);
                FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), HudPacket.idle());
            }
        }
        for (UUID id : new ArrayList<>(pendingJoins)) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) {
                sp.setGameMode(GameType.SURVIVAL);
            }
        }
        for (Placed p : deployables) {
            removeBlocks(p);
        }
        deployables.clear();
        onCleanup();
        level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(prevRegen, server);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(prevDaylight, server);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(prevMobSpawning, server);
        if (state() != MatchState.CLEANUP) {
            advance(MatchState.CLEANUP);
        }
        advance(MatchState.IDLE);
        slots.clear();
        byId.clear();
        byEntity.clear();
        activePings.clear();
        GameManager.clear(this);
    }

    protected void restoreHuman(Slot s, ServerPlayer sp) {
        sp.removeAllEffects();
        sp.setGameMode(s.originMode == null ? GameType.SURVIVAL : s.originMode);
        sp.getInventory().clearContent();
        if (s.savedInventory != null) {
            sp.getInventory().load(s.savedInventory);
        }
        sp.setHealth(sp.getMaxHealth());
        if (s.originPos != null) {
            sp.teleportTo(level, s.originPos.x, s.originPos.y, s.originPos.z, sp.getYRot(), sp.getXRot());
        }
    }

    /** A player who left mid-match gets their old inventory back when they next join (outside a match). */
    public static void restoreAbandoned(ServerPlayer sp) {
        SavedState state = ABANDONED.remove(sp.getUUID());
        if (state != null) {
            sp.getInventory().clearContent();
            sp.getInventory().load(state.inventory());
            sp.setGameMode(state.mode());
        }
    }

    // ------------------------------------------------------------------ spawning

    protected void spawnSlot(Slot s) {
        if (s.bot) {
            spawnBot(s);
        } else {
            spawnHuman(s);
        }
    }

    protected void spawnHuman(Slot s) {
        ServerPlayer sp = playerOf(s);
        if (sp == null) {
            return;
        }
        s.armor = ArmorModel.standard(initialArmor(s));
        s.down = null;
        Vec3 p = pickSpawn(s);
        sp.removeAllEffects();
        sp.setGameMode(GameType.SURVIVAL);
        sp.setHealth(sp.getMaxHealth());
        sp.getFoodData().setFoodLevel(20);
        sp.teleportTo(level, p.x, p.y, p.z, spawnYaw(s), 0.0F);
        giveLoadout(s, sp);
        afterSpawn(s);
    }

    protected void spawnBot(Slot s) {
        FLBotEntity bot = ModEntities.BOT.get().create(level);
        if (bot == null) {
            return;
        }
        s.armor = ArmorModel.standard(initialArmor(s));
        s.down = null;
        Vec3 p = pickSpawn(s);
        bot.moveTo(p.x, p.y, p.z, spawnYaw(s), 0.0F);
        bot.setTeam(s.team, teamColor(s.team));
        bot.setProfile(profile);
        bot.medkits = s.botMedkits;
        bot.mags = 6;
        bot.setCustomName(Component.literal(s.name));
        bot.setCustomNameVisible(true);
        level.addFreshEntity(bot);
        ResourceLocation id = s.primaryId == null ? null : ResourceLocation.tryParse(s.primaryId);
        if (id != null) {
            Weapons.get().equip(bot, id);
        }
        if (s.entityId != null) {
            byEntity.remove(s.entityId);
        }
        s.entityId = bot.getUUID();
        byEntity.put(s.entityId, s);
        afterSpawn(s);
    }

    protected final boolean standable(double x, double y, double z) {
        BlockPos feet = BlockPos.containing(x, y, z);
        return level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above());
    }

    protected final List<Position> enemyPositions(Slot s) {
        List<Position> enemies = new ArrayList<>();
        for (Slot o : slots) {
            if (o.team != s.team && isAlive(o) && o.entityId != null) {
                Entity e = entityOf(o);
                if (e != null) {
                    enemies.add(new Position(e.getX(), e.getY(), e.getZ()));
                }
            }
        }
        return enemies;
    }

    /** Spawn next to a calm squad leader (MASTER_SPEC 4.1). Returns null when that is not allowed or not safe. */
    protected final Vec3 squadLeaderSpawn(Slot s, double groundY) {
        SquadManager.Squad sq = squads.squadOf(squadKey(s));
        if (state() != MatchState.ACTIVE || sq == null || squads.isLeader(squadKey(s))) {
            return null;
        }
        Slot leader = byId.get(Integer.parseInt(sq.leader()));
        if (leader == null || !isAlive(leader) || leader.entityId == null
                || !SpawnValidator.canSpawnOnLeader(true, tickCounter, leader.lastDamagedTick, leader.lastAttackTick,
                config.squadSpawnQuietTicks())) {
            return null;
        }
        Entity le = entityOf(leader);
        if (le == null) {
            return null;
        }
        List<Position> enemies = enemyPositions(s);
        for (int i = 0; i < 8; i++) {
            double x = le.getX() + (level.random.nextDouble() - 0.5D) * 6.0D;
            double z = le.getZ() + (level.random.nextDouble() - 0.5D) * 6.0D;
            if (standable(x, le.getY(), z) && SpawnValidator.isSafe(new Position(x, le.getY(), z), enemies,
                    config.spawnDangerRadius())) {
                return new Vec3(x, le.getY(), z);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ combat events

    @Override
    public boolean onDeath(LivingEntity victim, DamageSource source) {
        if (state() != MatchState.ACTIVE) {
            return false;
        }
        Slot s = byEntity.get(victim.getUUID());
        if (s == null) {
            return false;
        }
        Entity k = source.getEntity();
        Slot killer = k == null ? null : byEntity.get(k.getUUID());
        LifeState st = s.life.state();
        if (st == LifeState.ALIVE) {
            if (!s.bot && victim instanceof ServerPlayer sp && canDown(s)) {
                enterDowned(s, sp);
                return true;
            }
            confirmDeath(s, killer);
            return !s.bot;
        }
        if (st == LifeState.DOWNED) {
            confirmDeath(s, killer);
            return !s.bot;
        }
        return !s.bot;
    }

    @Override
    public float onHurt(LivingEntity victim, DamageSource source, float amount) {
        Slot s = byEntity.get(victim.getUUID());
        if (s == null || state() != MatchState.ACTIVE) {
            return amount;
        }
        Entity attackerEntity = source.getEntity();
        Slot attacker = attackerEntity == null ? null : byEntity.get(attackerEntity.getUUID());
        s.lastDamagedTick = tickCounter;
        double fl = amount * HealthScale.FL_PER_MC;
        float finalAmount = (float) (s.armor.absorb(fl) / HealthScale.FL_PER_MC);
        if (attacker != null && attacker != s) {
            attacker.lastAttackTick = tickCounter;
            assistTracker.recordDamage(squadKey(s), squadKey(attacker), tickCounter);
            if (enemies(attacker, s) && attackerEntity instanceof ServerPlayer asp) {
                boolean kill = victim.getHealth() - finalAmount <= 0.0F;
                FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> asp), new HitMarkerPacket(kill));
            }
            if (victim instanceof FLBotEntity bot && attackerEntity instanceof LivingEntity le && enemies(attacker, s)) {
                bot.alertTo(le, 100);
                bot.investigate(le.position(), 100);
            }
        }
        return finalAmount;
    }

    @Override
    public boolean shouldBlockDamage(LivingEntity victim, DamageSource source) {
        Slot s = byEntity.get(victim.getUUID());
        if (s == null || state() != MatchState.ACTIVE) {
            return false;
        }
        LifeState st = s.life.state();
        if (st == LifeState.DEAD || st == LifeState.RESPAWNING || st == LifeState.SPECTATING || s.life.isProtected()) {
            return true;
        }
        Entity attacker = source.getEntity();
        Slot as = attacker == null ? null : byEntity.get(attacker.getUUID());
        if (as != null && as != s && as.team == s.team && !friendlyFire()) {
            return true;
        }
        if (as != null) {
            as.life.onFiredOrDamaged();
        }
        s.life.onFiredOrDamaged();
        return false;
    }

    private void enterDowned(Slot s, ServerPlayer sp) {
        s.life.down();
        s.down = newDownState();
        sp.setHealth(Math.max(2.0F, sp.getMaxHealth() * 0.25F));
        sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20 * 60, 6, false, false, false));
        sp.addEffect(new MobEffectInstance(MobEffects.JUMP, 20 * 60, 200, false, false, false));
        sp.getInventory().setItem(8, ItemStack.EMPTY);
        sp.getInventory().selected = 8;        // empty hand: a downed player cannot shoot
        sp.sendSystemMessage(Component.literal("[FL] You are down! A teammate can revive you by crouching next to you."));
        onDowned(s);
    }

    /** Confirmed death: counters, score, kill feed, then the mode's own consequences. */
    protected final void confirmDeath(Slot s, Slot killer) {
        s.life.die(respawnDelay());
        s.deaths++;
        s.down = null;
        if (killer != null && killer != s) {
            if (enemies(killer, s)) {
                killer.kills++;
                score.add(squadKey(killer), ScoreEvent.KILL);
            }
            Set<String> assisters = assistTracker.assistersOnKill(squadKey(s), squadKey(killer), tickCounter);
            for (String a : assisters) {
                Slot as = byId.get(Integer.parseInt(a));
                if (as != null && enemies(as, s)) {
                    as.assists++;
                    score.add(a, ScoreEvent.ASSIST);
                }
            }
        } else {
            assistTracker.assistersOnKill(squadKey(s), "", tickCounter);
        }
        sendKillFeed(killer, s);
        if (s.bot && s.entityId != null) {
            byEntity.remove(s.entityId);
        }
        onConfirmedDeath(s, killer);
        if (!s.bot) {
            ServerPlayer sp = playerOf(s);
            if (sp != null) {
                sp.removeAllEffects();
                sp.setHealth(sp.getMaxHealth());
                sp.setGameMode(GameType.SPECTATOR);
            }
        }
    }

    private void tickDowned() {
        for (Slot s : new ArrayList<>(slots)) {
            if (s.life.state() != LifeState.DOWNED || s.down == null || s.entityId == null) {
                continue;
            }
            Entity e = entityOf(s);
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
                    score.add(squadKey(reviver), ScoreEvent.REVIVE);
                }
                s.down = null;
                onRevived(s);
            } else if (outcome == DownState.Outcome.BLED_OUT) {
                confirmDeath(s, null);
            }
        }
    }

    private Slot findReviver(Slot downed, Entity downedEntity) {
        for (Slot r : slots) {
            if (r == downed || r.team != downed.team || !isAlive(r) || r.entityId == null || !canRevive(r)) {
                continue;
            }
            Entity re = entityOf(r);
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

    // ------------------------------------------------------------------ GameSession: player actions

    @Override
    public void onHealedAlly(ServerPlayer healer, LivingEntity target) {
        Slot h = byEntity.get(healer.getUUID());
        Slot t = byEntity.get(target.getUUID());
        if (h != null && t != null && h != t && h.team == t.team) {
            score.add(squadKey(h), ScoreEvent.HEAL);
        }
    }

    @Override
    public boolean addArmor(ServerPlayer player, int amount) {
        Slot s = byEntity.get(player.getUUID());
        if (s == null || state() != MatchState.ACTIVE || !isAlive(s)) {
            return false;
        }
        s.armor = ArmorModel.standard(Math.min(100, s.armor.armor() + amount));
        player.sendSystemMessage(Component.literal("[FL] Armor +" + amount + " (" + s.armor.armor() + ")"));
        return true;
    }

    @Override
    public void onBotUsedMedkit(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s != null) {
            s.botMedkits = bot.medkits;
        }
    }

    // ------------------------------------------------------------------ pings, orders, spotting

    @Override
    public void handlePing(ServerPlayer sp, byte kind) {
        Slot s = byEntity.get(sp.getUUID());
        if (s == null || state() != MatchState.ACTIVE || !isAlive(s)) {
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
        Slot target = ehr == null ? null : byEntity.get(ehr.getEntity().getUUID());
        if (kind == 1) {
            type = PingType.DANGER;
        } else if (kind == 2) {
            type = PingType.MOVE;
        } else if (target != null && enemies(target, s)) {
            type = PingType.ENEMY;
        } else {
            type = contextPing(s, pos);
        }
        if (!pingBoard.add(squadKey(s), s.team, type, pos.x, pos.y, pos.z, tickCounter)) {
            return;
        }
        activePings.removeIf(a -> a.ping.owner().equals(squadKey(s)));
        activePings.add(new ActivePing(new PingBoard.Ping(squadKey(s), s.team, type, pos.x, pos.y, pos.z, tickCounter)));
        if (type == PingType.ENEMY && ehr != null) {
            spot(s.team, ehr.getEntity());
        }
        SquadManager.Squad sq = squads.squadOf(squadKey(s));
        if (sq != null && type != PingType.DANGER && type != PingType.LOCATION) {
            squadOrders.put(sq.id(), new SquadOrder(type, pos, tickCounter + 600));      // BOTs of the squad follow
        }
        for (Slot t : humans()) {
            ServerPlayer tp = playerOf(t);
            if (tp != null && t.team == s.team) {
                tp.sendSystemMessage(Component.literal("[FL] " + s.name + " pinged: " + type.name()));
                tp.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.6F);
            }
        }
    }

    /** What a ping at a plain location means in this mode (attack/defend an objective, else just a location). */
    protected PingType contextPing(Slot s, Vec3 pos) {
        return PingType.LOCATION;
    }

    private void spot(int team, Entity enemy) {
        List<Spotted> list = spotted.computeIfAbsent(team, k -> new ArrayList<>());
        list.removeIf(sp -> sp.id().equals(enemy.getUUID()));
        list.add(new Spotted(enemy.getUUID(), enemy.position(), tickCounter));
    }

    @Override
    public void reportEnemy(FLBotEntity bot, LivingEntity enemy) {
        spot(bot.teamIndex(), enemy);
    }

    @Override
    public LivingEntity spottedEnemyFor(FLBotEntity bot) {
        List<Spotted> list = spotted.get(bot.teamIndex());
        if (list == null) {
            return null;
        }
        LivingEntity best = null;
        double bestD = 70.0D * 70.0D;
        for (Spotted sp : list) {
            if (level.getEntity(sp.id()) instanceof LivingEntity le && le.isAlive()) {
                double d = bot.distanceToSqr(le);
                if (d < bestD) {
                    bestD = d;
                    best = le;
                }
            }
        }
        return best;
    }

    private void tickGunfireAndSpotting() {
        for (Slot s : humans()) {
            Entity e = entityOf(s);
            if (e == null || !isAlive(s)) {
                continue;
            }
            s.lastPos = e.position();
            if (e instanceof LivingEntity le && Weapons.get().holdsGun(le)) {
                int ammo = Weapons.get().ammoInMagazine(le);
                if (s.lastAmmo >= 0 && ammo < s.lastAmmo) {
                    noteGunfire(e);
                }
                s.lastAmmo = ammo;
            } else {
                s.lastAmmo = -1;
            }
            if (tickCounter % 10 == 0 && e instanceof ServerPlayer sp && sp.isUsingItem() && sp.getUseItem().is(Items.SPYGLASS)) {
                spotThroughBinoculars(s, sp);
            }
        }
    }

    /** Recon: whatever the binoculars are aimed at gets spotted for the team (and glows briefly). */
    private void spotThroughBinoculars(Slot s, ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition();
        Vec3 look = sp.getViewVector(1.0F);
        double range = 140.0D;
        BlockHitResult bhr = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, sp));
        double reach = bhr.getType() == HitResult.Type.MISS ? range : eye.distanceTo(bhr.getLocation());
        EntityHitResult ehr = ProjectileUtil.getEntityHitResult(level, sp, eye, eye.add(look.scale(reach)),
                sp.getBoundingBox().expandTowards(look.scale(reach)).inflate(2.0D),
                e -> e instanceof LivingEntity && e.isAlive() && e != sp);
        if (ehr == null) {
            return;
        }
        Slot target = byEntity.get(ehr.getEntity().getUUID());
        if (target != null && enemies(target, s)) {
            boolean fresh = spotted.getOrDefault(s.team, List.of()).stream().noneMatch(x -> x.id().equals(ehr.getEntity().getUUID()));
            spot(s.team, ehr.getEntity());
            if (ehr.getEntity() instanceof LivingEntity le) {
                le.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false, false));
            }
            if (fresh) {
                score.add(squadKey(s), ScoreEvent.SPOTTING);
            }
        }
    }

    @Override
    public void noteGunfire(Entity shooter) {
        Slot s = byEntity.get(shooter.getUUID());
        if (s == null) {
            return;
        }
        for (Slot o : slots) {
            if (!o.bot || o.team == s.team || !isAlive(o) || o.entityId == null) {
                continue;
            }
            if (entityOf(o) instanceof FLBotEntity bot && bot.distanceToSqr(shooter) <= GUNFIRE_RADIUS * GUNFIRE_RADIUS) {
                bot.investigate(shooter.position(), 120);
            }
        }
    }

    // ------------------------------------------------------------------ BOT interface

    @Override
    public LivingEntity findEnemy(FLBotEntity bot, double range, double fovDegrees) {
        LivingEntity best = null;
        double bestDist = range * range;
        double cosHalfFov = Math.cos(Math.toRadians(fovDegrees / 2.0D));
        Vec3 look = bot.getViewVector(1.0F);
        for (Slot s : slots) {
            if (s.team == bot.teamIndex() || isOut(s) || s.entityId == null) {
                continue;
            }
            Entity e = entityOf(s);
            if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            double d = bot.distanceToSqr(living);
            if (d >= bestDist) {
                continue;
            }
            Vec3 to = living.position().subtract(bot.position()).normalize();
            if (to.dot(look) < cosHalfFov) {
                continue;                                   // outside the field of view: it cannot see them
            }
            if (bot.hasLineOfSight(living)) {
                bestDist = d;
                best = living;
            }
        }
        return best;
    }

    @Override
    public Vec3 destinationFor(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s == null) {
            return null;
        }
        Vec3 d = modeDestination(bot, s);
        if (d == null) {
            return null;
        }
        return d.add((bot.getRandom().nextDouble() - 0.5D) * 6.0D, 0.0D, (bot.getRandom().nextDouble() - 0.5D) * 6.0D);
    }

    @Override
    public Vec3 orderFor(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s == null) {
            return null;
        }
        SquadManager.Squad sq = squads.squadOf(squadKey(s));
        SquadOrder o = sq == null ? null : squadOrders.get(sq.id());
        return o == null || o.until < tickCounter ? null : o.pos();
    }

    @Override
    public Vec3 leaderPositionFor(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s == null) {
            return null;
        }
        SquadManager.Squad sq = squads.squadOf(squadKey(s));
        if (sq == null || squads.isLeader(squadKey(s))) {
            return null;
        }
        Slot leader = byId.get(Integer.parseInt(sq.leader()));
        Entity le = leader == null || !isAlive(leader) ? null : entityOf(leader);
        return le == null ? null : le.position();
    }

    @Override
    public Entity downedAllyFor(FLBotEntity bot) {
        Slot me = byEntity.get(bot.getUUID());
        if (me == null || !canRevive(me)) {
            return null;
        }
        for (Slot o : slots) {
            if (o != me && o.team == me.team && o.life.state() == LifeState.DOWNED && o.entityId != null) {
                Entity e = entityOf(o);
                if (e != null && bot.distanceToSqr(e) <= 40.0D * 40.0D) {
                    return e;
                }
            }
        }
        return null;
    }

    @Override
    public void reequip(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s != null && s.primaryId != null) {
            ResourceLocation id = ResourceLocation.tryParse(s.primaryId);
            if (id != null) {
                Weapons.get().equip(bot, id);
            }
        }
    }

    @Override
    public ItemEntity lootFor(FLBotEntity bot) {
        return null;
    }

    @Override
    public boolean tryPickup(FLBotEntity bot, ItemEntity item) {
        return false;
    }

    private void refreshHumanDistances() {
        humanDistance.clear();
        List<Vec3> hp = new ArrayList<>();
        for (Slot h : humans()) {
            Entity e = entityOf(h);
            if (e != null) {
                hp.add(e.position());
            }
        }
        for (Slot s : slots) {
            if (!s.bot || s.entityId == null) {
                continue;
            }
            Entity e = entityOf(s);
            if (e == null) {
                continue;
            }
            double best = Double.MAX_VALUE;
            for (Vec3 p : hp) {
                best = Math.min(best, e.position().distanceTo(p));
            }
            humanDistance.put(s.id, best);
        }
    }

    @Override
    public AiLod lodFor(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s == null) {
            return AiLod.FULL;
        }
        boolean inCombat = tickCounter - Math.max(s.lastDamagedTick, s.lastAttackTick) < 100;
        return AiLod.classify(humanDistance.getOrDefault(s.id, 0.0D), inCombat);
    }

    // ------------------------------------------------------------------ resupply and deployables

    @Override
    public Vec3 resupplyFor(FLBotEntity bot) {
        Slot me = byEntity.get(bot.getUUID());
        if (me == null) {
            return null;
        }
        Vec3 best = null;
        double bestD = 60.0D * 60.0D;
        for (Placed p : deployables) {
            if (p.type == DeployableType.AMMO_BOX && p.team == me.team && p.charges > 0) {
                double d = bot.position().distanceToSqr(p.center);
                if (d < bestD) {
                    bestD = d;
                    best = p.center;
                }
            }
        }
        for (Slot o : slots) {
            if (o != me && o.team == me.team && isAlive(o) && "support".equals(o.classId) && o.entityId != null) {
                Entity e = entityOf(o);
                if (e != null && bot.distanceToSqr(e) < bestD) {
                    bestD = bot.distanceToSqr(e);
                    best = e.position();
                }
            }
        }
        return best;
    }

    @Override
    public boolean resupply(FLBotEntity bot) {
        Slot me = byEntity.get(bot.getUUID());
        if (me == null) {
            return false;
        }
        for (Placed p : deployables) {
            if (p.type == DeployableType.AMMO_BOX && p.team == me.team && p.charges > 0
                    && bot.position().distanceToSqr(p.center) <= 9.0D) {
                p.charges--;
                bot.mags = 6;
                Slot owner = byId.get(p.owner);
                if (owner != null) {
                    score.add(squadKey(owner), ScoreEvent.RESUPPLY);
                }
                return true;
            }
        }
        for (Slot o : slots) {
            if (o != me && o.team == me.team && isAlive(o) && "support".equals(o.classId) && o.entityId != null) {
                Entity e = entityOf(o);
                if (e != null && bot.distanceToSqr(e) <= 12.0D && tickCounter - o.lastResupplyTick > 200) {
                    o.lastResupplyTick = tickCounter;
                    bot.mags = 6;
                    score.add(squadKey(o), ScoreEvent.RESUPPLY);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean tryDeployForBot(FLBotEntity bot) {
        Slot s = byEntity.get(bot.getUUID());
        if (s == null || !"support".equals(s.classId) || !allowDeployables() || bot.tickCount - bot.lastDeployTick < 1200) {
            return false;
        }
        for (Placed p : deployables) {
            if (p.type == DeployableType.AMMO_BOX && p.team == s.team && bot.position().distanceToSqr(p.center) < 400.0D) {
                return false;                                  // one is already nearby
            }
        }
        Direction facing = bot.getDirection();
        boolean ok = place(DeployableType.AMMO_BOX, s, BlockPos.containing(bot.position().add(0, 0, 0)).relative(facing, 2), facing);
        if (ok) {
            bot.lastDeployTick = bot.tickCount;
        }
        return ok;
    }

    @Override
    public boolean deploy(ServerPlayer sp, String typeKey) {
        Slot s = byEntity.get(sp.getUUID());
        DeployableType type = DeployableType.byKey(typeKey).orElse(null);
        if (s == null || type == null || state() != MatchState.ACTIVE || !isAlive(s) || !allowDeployables()) {
            return false;
        }
        Vec3 eye = sp.getEyePosition();
        BlockHitResult bhr = level.clip(new ClipContext(eye, eye.add(sp.getViewVector(1.0F).scale(6.0D)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        if (bhr.getType() == HitResult.Type.MISS) {
            sp.sendSystemMessage(Component.literal("[FL] Aim at the ground within 6 blocks to place it."));
            return false;
        }
        BlockPos base = bhr.getBlockPos().relative(bhr.getDirection());
        boolean ok = place(type, s, base, sp.getDirection());
        if (!ok) {
            sp.sendSystemMessage(Component.literal("[FL] Cannot place that here (limit reached or no room)."));
        }
        return ok;
    }

    private boolean place(DeployableType type, Slot owner, BlockPos base, Direction facing) {
        int ownerCount = 0;
        int teamCount = 0;
        for (Placed p : deployables) {
            if (p.team == owner.team) {
                teamCount++;
                if (p.owner == owner.id && p.type == type) {
                    ownerCount++;
                }
            }
        }
        if (!DeployableType.canPlace(type, ownerCount, teamCount)) {
            return false;
        }
        Direction side = facing.getClockWise();                 // walls extend sideways to where the placer looks
        List<BlockPos> positions = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();
        switch (type) {
            case SANDBAGS -> {
                for (int i = -1; i <= 1; i++) {
                    positions.add(base.relative(side, i));
                    states.add(Blocks.SANDSTONE.defaultBlockState());
                }
                positions.add(base.above());
                states.add(Blocks.SANDSTONE.defaultBlockState());
            }
            case BARRICADE -> {
                for (int i = -1; i <= 1; i++) {
                    for (int h = 0; h < 2; h++) {
                        positions.add(base.relative(side, i).above(h));
                        states.add(Blocks.IRON_BARS.defaultBlockState());
                    }
                }
            }
            case AMMO_BOX -> {
                positions.add(base);
                states.add(Blocks.GREEN_CONCRETE.defaultBlockState());
            }
            case MED_STATION -> {
                positions.add(base);
                states.add(Blocks.WHITE_CONCRETE.defaultBlockState());
                positions.add(base.above());
                states.add(Blocks.RED_CONCRETE.defaultBlockState());
            }
        }
        for (BlockPos p : positions) {
            if (!level.isEmptyBlock(p)) {
                return false;                                    // only into free space
            }
        }
        Placed placed = new Placed(type, owner.id, owner.team, tickCounter + type.lifetimeTicks());
        for (int i = 0; i < positions.size(); i++) {
            level.setBlock(positions.get(i), states.get(i), Block.UPDATE_ALL);
            placed.blocks.add(positions.get(i));
        }
        placed.center = Vec3.atCenterOf(base);
        deployables.add(placed);
        return true;
    }

    private void removeBlocks(Placed p) {
        for (BlockPos pos : p.blocks) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private void tickDeployables() {
        if (deployables.isEmpty()) {
            return;
        }
        for (Placed p : new ArrayList<>(deployables)) {
            if (tickCounter >= p.expireTick || (p.type == DeployableType.AMMO_BOX && p.charges <= 0)) {
                removeBlocks(p);
                deployables.remove(p);
                continue;
            }
            if (tickCounter - p.lastEffectTick < 20) {
                continue;
            }
            p.lastEffectTick = tickCounter;
            Slot owner = byId.get(p.owner);
            for (Slot s : slots) {
                if (s.team != p.team || !isAlive(s) || s.entityId == null) {
                    continue;
                }
                Entity e = entityOf(s);
                if (e == null) {
                    continue;
                }
                double d2 = e.position().distanceToSqr(p.center);
                if (p.type == DeployableType.MED_STATION && d2 <= 16.0D && e instanceof LivingEntity le
                        && le.getHealth() < le.getMaxHealth()) {
                    le.heal(1.0F);
                    if (owner != null && owner != s && tickCounter % 100 < 20) {
                        score.add(squadKey(owner), ScoreEvent.HEAL);
                    }
                } else if (p.type == DeployableType.AMMO_BOX && d2 <= 12.0D && p.charges > 0) {
                    if (s.bot && e instanceof FLBotEntity bot && bot.mags < 4) {
                        bot.mags = 6;
                        p.charges--;
                    } else if (!s.bot && e instanceof ServerPlayer sp && tickCounter - s.lastResupplyTick > 200 && s.primaryId != null) {
                        ResourceLocation gun = ResourceLocation.tryParse(s.primaryId);
                        if (gun != null) {
                            for (ItemStack ammo : Weapons.get().createAmmo(gun, 1)) {
                                sp.getInventory().add(ammo);
                            }
                            s.lastResupplyTick = tickCounter;
                            p.charges--;
                            if (owner != null && owner != s) {
                                score.add(squadKey(owner), ScoreEvent.RESUPPLY);
                            }
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ players joining and leaving

    @Override
    public void onLogin(ServerPlayer sp) {
        Slot back = disconnectedByPlayer.remove(sp.getUUID());
        if (back != null) {                                      // came back within the takeover window
            back.disconnected = false;
            back.entityId = sp.getUUID();
            byEntity.put(back.entityId, back);
            if (state() == MatchState.ACTIVE && isAlive(back)) {
                spawnHuman(back);
            } else {
                sp.setGameMode(GameType.SPECTATOR);
            }
            return;
        }
        if (byEntity.containsKey(sp.getUUID()) || pendingJoins.contains(sp.getUUID())) {
            return;
        }
        if (!allowLateJoin() || state() == MatchState.RESULTS) {
            sp.setGameMode(GameType.SPECTATOR);
            sp.sendSystemMessage(Component.literal("[FL] A match is running. You are spectating."));
            return;
        }
        ABANDONED.put(sp.getUUID(), new SavedState(sp.getInventory().save(new ListTag()), sp.gameMode.getGameModeForPlayer()));
        pendingJoins.add(sp.getUUID());
        sp.setGameMode(GameType.SPECTATOR);
        sp.sendSystemMessage(Component.literal("[FL] You will take over a BOT at the next safe moment."));
    }

    @Override
    public void onLogout(UUID playerId) {
        Slot s = byEntity.get(playerId);
        pendingJoins.remove(playerId);
        if (s == null || s.bot) {
            return;
        }
        ServerPlayer sp = server.getPlayerList().getPlayer(playerId);
        if (sp != null) {
            ABANDONED.put(playerId, new SavedState(s.savedInventory == null ? new ListTag() : s.savedInventory,
                    s.originMode == null ? GameType.SURVIVAL : s.originMode));
            Entity e = sp;
            s.lastPos = e.position();
        }
        byEntity.remove(playerId);
        s.disconnected = true;
        s.botTakeoverTick = tickCounter + BOT_TAKEOVER_TICKS;
        disconnectedByPlayer.put(playerId, s);
        if (humans().isEmpty() && disconnectedByPlayer.size() == slots.stream().filter(x -> !x.bot).count()) {
            if (pendingJoins.isEmpty()) {
                cleanup("All human players left");
            }
        }
    }

    @Override
    public void leave(ServerPlayer sp) {
        Slot s = byEntity.get(sp.getUUID());
        if (s == null) {
            return;
        }
        restoreHuman(s, sp);
        FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), HudPacket.idle());
        byEntity.remove(sp.getUUID());
        if (humans().size() <= 1) {
            cleanup("Last human player left");
            return;
        }
        convertToBot(s, sp.position());
    }

    private void tickDisconnects() {
        if (disconnectedByPlayer.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Slot> e : new ArrayList<>(disconnectedByPlayer.entrySet())) {
            Slot s = e.getValue();
            if (tickCounter >= s.botTakeoverTick) {
                disconnectedByPlayer.remove(e.getKey());
                convertToBot(s, s.lastPos);
            }
        }
        if (humans().isEmpty() && disconnectedByPlayer.isEmpty() && pendingJoins.isEmpty()) {
            cleanup("No human players left");
        }
    }

    /** A leaving player's slot is filled by a BOT so team and squad sizes stay the same. */
    private void convertToBot(Slot s, Vec3 pos) {
        s.bot = true;
        s.disconnected = false;
        s.name = "BOT-" + s.id;
        s.entityId = null;
        s.down = null;
        if (state() == MatchState.ACTIVE && s.life.state() == LifeState.DOWNED) {
            confirmDeath(s, null);
        } else if (state() == MatchState.ACTIVE && isAlive(s)) {
            spawnBot(s);
            Entity e = entityOf(s);
            if (e != null && pos != null) {
                e.moveTo(pos.x, pos.y, pos.z);                    // the BOT takes over where the player stood
            }
        }
    }

    private void tickJoins() {
        if (pendingJoins.isEmpty() || tickCounter % 20 != 0) {
            return;
        }
        for (UUID id : new ArrayList<>(pendingJoins)) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp == null) {
                pendingJoins.remove(id);
                continue;
            }
            int team = smallestHumanTeam();
            Slot target = findReplaceableBot(team);
            if (target == null) {
                for (int t = 0; t < teamCount() && target == null; t++) {
                    target = findReplaceableBot(t);
                }
            }
            if (target != null) {
                pendingJoins.remove(id);
                takeOver(target, sp);
            }
        }
    }

    private int smallestHumanTeam() {
        int best = 0;
        long bestCount = Long.MAX_VALUE;
        for (int t = 0; t < teamCount(); t++) {
            final int team = t;
            long c = humans().stream().filter(h -> h.team == team).count();
            if (c < bestCount) {
                bestCount = c;
                best = t;
            }
        }
        return best;
    }

    /** A BOT that is dead/waiting, or alive but not in a fight, can be replaced without anyone noticing. */
    private Slot findReplaceableBot(int team) {
        Slot calm = null;
        for (Slot s : slots) {
            if (!s.bot || s.team != team) {
                continue;
            }
            if (isOut(s)) {
                return s;
            }
            if (isAlive(s) && calm == null && tickCounter - Math.max(s.lastDamagedTick, s.lastAttackTick) > 200) {
                calm = s;
            }
        }
        return calm;
    }

    private void takeOver(Slot s, ServerPlayer sp) {
        Entity old = entityOf(s);
        Vec3 pos = old == null ? null : old.position();
        if (old != null) {
            old.discard();
            byEntity.remove(old.getUUID());
        }
        s.bot = false;
        s.disconnected = false;
        s.name = sp.getGameProfile().getName();
        s.entityId = sp.getUUID();
        s.originPos = sp.position();
        s.originMode = sp.gameMode.getGameModeForPlayer();
        SavedState saved = ABANDONED.remove(sp.getUUID());
        s.savedInventory = saved != null ? saved.inventory() : sp.getInventory().save(new ListTag());
        if (saved != null) {
            s.originMode = saved.mode();
        }
        byEntity.put(s.entityId, s);
        if (isAlive(s)) {
            spawnHuman(s);
            if (pos != null) {
                sp.teleportTo(level, pos.x, pos.y, pos.z, sp.getYRot(), sp.getXRot());
            }
        } else {
            sp.setGameMode(GameType.SPECTATOR);
        }
        sp.sendSystemMessage(Component.literal("[FL] You joined " + teamName(s.team) + "."));
    }

    // ------------------------------------------------------------------ HUD, kill feed, pings

    private void sendHud() {
        for (Slot s : humans()) {
            ServerPlayer sp = playerOf(s);
            if (sp == null) {
                continue;
            }
            HudExtra x = hudExtra(s);
            List<HudPacket.SquadEntry> squad = new ArrayList<>();
            SquadManager.Squad sq = squads.squadOf(squadKey(s));
            if (sq != null) {
                for (String m : sq.members()) {
                    Slot ms = byId.get(Integer.parseInt(m));
                    if (ms == null || ms == s) {
                        continue;
                    }
                    int hp = 0;
                    float px = 0;
                    float pz = 0;
                    Entity me = ms.entityId == null ? null : entityOf(ms);
                    if (me instanceof LivingEntity le) {
                        hp = HealthScale.toFl(le.getHealth(), le.getMaxHealth());
                        px = (float) le.getX();
                        pz = (float) le.getZ();
                    }
                    squad.add(new HudPacket.SquadEntry(ms.name, (byte) hp, (byte) ms.life.state().ordinal(),
                            squads.isLeader(m), px, pz));
                }
            }
            List<HudPacket.Marker> markers = new ArrayList<>(x.markers());
            for (Spotted spot : spotted.getOrDefault(s.team, List.of())) {
                Entity se = level.getEntity(spot.id());
                Vec3 p = se != null ? se.position() : spot.pos();
                markers.add(new HudPacket.Marker(HudPacket.MARKER_ENEMY, (float) p.x, (float) p.z, 0));
            }
            for (ActivePing ap : activePings) {
                if (ap.ping.team() == s.team) {
                    markers.add(new HudPacket.Marker(HudPacket.MARKER_PING, (float) ap.ping.x(), (float) ap.ping.z(), 0));
                }
            }
            int down = 0;
            int revive = 0;
            if (s.down != null) {
                down = s.down.downRemainingTicks();
                revive = s.down.reviveProgressTicks();
            }
            FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new HudPacket(
                    x.mode(), (byte) state().ordinal(), x.remainingTicks(), x.info(), x.objectives(), (byte) s.team,
                    (short) HealthScale.toFl(sp.getHealth(), sp.getMaxHealth()), (short) s.armor.armor(),
                    (byte) s.life.state().ordinal(), (short) Math.min(s.life.respawnRemainingTicks(), 30000),
                    (short) down, (short) revive, (short) s.kills, (short) s.deaths, (short) s.assists,
                    clampShort(score.total(squadKey(s))), squad, markers,
                    x.leftName(), x.rightName(), x.leftColor(), x.rightColor()));
        }
    }

    private void sendKillFeed(Slot killer, Slot victim) {
        KillFeedPacket packet = new KillFeedPacket(killer == null ? "" : killer.name, victim.name,
                (byte) (killer == null ? 0 : killer.team), (byte) victim.team);
        for (Slot s : humans()) {
            ServerPlayer sp = playerOf(s);
            if (sp != null) {
                FLNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), packet);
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

    private void showPings() {
        activePings.removeIf(a -> (a.ticksLeft -= 5) <= 0);
        for (ActivePing a : activePings) {
            DustParticleOptions dust = new DustParticleOptions(pingColor(a.ping.type()), 2.0F);
            for (Slot t : humans()) {
                ServerPlayer tp = playerOf(t);
                if (tp == null || t.team != a.ping.team()) {
                    continue;
                }
                for (int i = 0; i < 6; i++) {
                    level.sendParticles(tp, dust, true, a.ping.x(), a.ping.y() + i * 0.5D, a.ping.z(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
                }
            }
        }
    }
}
