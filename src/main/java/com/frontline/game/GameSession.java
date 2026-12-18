package com.frontline.game;

import com.frontline.bot.AiLod;
import com.frontline.bot.TickProfiler;
import com.frontline.entity.FLBotEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * What the rest of the mod (events, packets, items, BOT brains) may ask of the running match, independent of the
 * game mode. Frontline, Battle Royale and Standoff each implement it through {@link MatchSession}.
 */
public interface GameSession {
    int modeId();

    void tick();

    void cleanup(String reason);

    boolean isCombatActive();

    long gameTick();

    // ---- players
    void onLogin(ServerPlayer player);

    void onLogout(UUID playerId);

    void leave(ServerPlayer player);

    boolean isParticipant(UUID entityId);

    // ---- combat events (server)
    boolean onDeath(LivingEntity victim, DamageSource source);

    float onHurt(LivingEntity victim, DamageSource source, float amount);

    boolean shouldBlockDamage(LivingEntity victim, DamageSource source);

    // ---- player actions (server validates)
    void handlePing(ServerPlayer player, byte kind);

    boolean deploy(ServerPlayer player, String type);

    boolean addArmor(ServerPlayer player, int amount);

    void onHealedAlly(ServerPlayer healer, LivingEntity target);

    // ---- BOT interface
    LivingEntity findEnemy(FLBotEntity bot, double range, double fovDegrees);

    LivingEntity spottedEnemyFor(FLBotEntity bot);

    /** A BOT saw an enemy: share it with the team (Spotting). */
    void reportEnemy(FLBotEntity bot, LivingEntity enemy);

    Vec3 destinationFor(FLBotEntity bot);

    /** A squad order (from a ping) that overrides the default destination, or null. */
    Vec3 orderFor(FLBotEntity bot);

    /** Position of the squad leader when this BOT is not the leader, else null. */
    Vec3 leaderPositionFor(FLBotEntity bot);

    Entity downedAllyFor(FLBotEntity bot);

    /** Where a BOT without magazines can get ammo (ammo box or Support ally), or null. */
    Vec3 resupplyFor(FLBotEntity bot);

    /** Called when the BOT stands at the resupply point. Returns true if it was resupplied. */
    boolean resupply(FLBotEntity bot);

    /** Battle Royale loot a BOT wants, or null (other modes). */
    ItemEntity lootFor(FLBotEntity bot);

    boolean tryPickup(FLBotEntity bot, ItemEntity item);

    /** Support BOTs place an ammo box when none is around. Returns true if something was placed. */
    boolean tryDeployForBot(FLBotEntity bot);

    AiLod lodFor(FLBotEntity bot);

    TickProfiler profiler();

    void noteGunfire(Entity shooter);

    void reequip(FLBotEntity bot);

    /** HP fraction below which this BOT should fall back (depends on its profile). */
    void onBotUsedMedkit(FLBotEntity bot);
}
