package com.frontline.bot;

import com.frontline.entity.FLBotEntity;
import com.frontline.game.GameManager;
import com.frontline.game.GameSession;
import com.frontline.weapon.FireResult;
import com.frontline.weapon.Weapons;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * BOT brain. Perception, decisions and navigation run on a staggered schedule (AiScheduler + AiLod, measured by
 * TickProfiler); shooting runs every tick while engaged. BOTs only react to what they can actually see or hear
 * (line of sight, field of view, gunfire, being shot, teammates' reports): no wall-hacks.
 *
 * Behaviours: advance on the objective (squad orders from pings, follow the leader), engage while strafing,
 * take cover and peek, fall back and heal when hurt, revive downed allies (medics), get ammo (resupply),
 * loot (Battle Royale), react to gunfire and to being shot, share sightings with the team.
 */
public class BotCombatGoal extends Goal {
    private enum Mode { ADVANCE, ENGAGE, COVER, RETREAT, REVIVE, RESUPPLY, LOOT }

    private final FLBotEntity bot;

    private Mode mode = Mode.ADVANCE;
    private LivingEntity target;
    private int lastSeenTick = -1000;
    private Vec3 lastKnownPos;
    private Vec3 coverPos;
    private int coverUntil;
    private Entity reviveTarget;
    private ItemEntity lootTarget;
    private Vec3 resupplyPoint;
    private AiLod lod = AiLod.FULL;
    private int lodRefreshAt;
    private int reactionLeft;
    private int burstLeft = 5;
    private int pauseLeft;
    private int reloadLeft;
    private int healLeft;
    private int strafeDir = 1;
    private int strafeUntil;
    private int losCheckAt;
    private boolean hasLos;

    public BotCombatGoal(FLBotEntity bot) {
        this.bot = bot;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return GameManager.current() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void tick() {
        GameSession g = GameManager.current();
        if (g == null || !g.isCombatActive()) {
            return;
        }
        long t0 = System.nanoTime();
        BotProfile p = bot.profile();
        int now = bot.tickCount;
        long gt = g.gameTick();
        if (now >= lodRefreshAt) {
            lod = g.lodFor(bot);
            lodRefreshAt = now + 20;
        }
        AiLod eff = (target != null || now < bot.alertUntil) ? AiLod.FULL : lod;

        if (healLeft > 0) {                                   // standing still, using a medkit
            bot.getNavigation().stop();
            if (--healLeft == 0) {
                bot.heal(8.0F);
                bot.medkits = Math.max(0, bot.medkits - 1);
                g.onBotUsedMedkit(bot);
            }
            return;
        }
        if (AiScheduler.shouldRun(bot.getId(), gt, p.perceptionTicks(), eff)) {
            long a = System.nanoTime();
            perceive(g, p, now);
            g.profiler().record("perception", System.nanoTime() - a);
        }
        if (AiScheduler.shouldRun(bot.getId(), gt, 30, eff)) {
            long a = System.nanoTime();
            decide(g, p, now);
            g.profiler().record("decision", System.nanoTime() - a);
        }
        if (AiScheduler.shouldRun(bot.getId(), gt, p.navigationTicks(), eff)) {
            long a = System.nanoTime();
            navigate(g, p, now);
            g.profiler().record("navigation", System.nanoTime() - a);
        }
        act(g, p, now);
        g.profiler().record("bot_tick", System.nanoTime() - t0);
    }

    // ------------------------------------------------------------------ perception

    private void perceive(GameSession g, BotProfile p, int now) {
        LivingEntity visible = g.findEnemy(bot, p.detectionRange(), p.fovDegrees());
        if (visible != null) {
            if (visible != target) {
                target = visible;
                reactionLeft = p.reactionTicks();
            }
            lastSeenTick = now;
            lastKnownPos = visible.position();
            if (p.awareness() > 0.3D) {
                g.reportEnemy(bot, visible);                   // share the sighting with the team
            }
        } else if (bot.alertTarget != null && now < bot.alertUntil && bot.alertTarget.isAlive()
                && bot.hasLineOfSight(bot.alertTarget)) {
            if (bot.alertTarget != target) {
                target = bot.alertTarget;
                reactionLeft = p.reactionTicks();
            }
            lastSeenTick = now;
            lastKnownPos = target.position();
        } else if (target != null && (!target.isAlive() || now - lastSeenTick > 80)) {
            target = null;
        }
        if (target == null && bot.getRandom().nextDouble() < p.awareness()) {
            LivingEntity spotted = g.spottedEnemyFor(bot);       // a teammate saw someone: go and look
            if (spotted != null) {
                lastKnownPos = spotted.position();
                lastSeenTick = now - 40;
            }
        }
    }

    // ------------------------------------------------------------------ decisions

    private void decide(GameSession g, BotProfile p, int now) {
        double hp = bot.getHealth() / bot.getMaxHealth();
        boolean armed = Weapons.get().holdsGun(bot);
        boolean recentlyHurt = now - bot.getLastHurtByMobTimestamp() < 100 && bot.getLastHurtByMobTimestamp() > 0;

        if (hp < p.retreatHpFraction()) {
            if ((target == null || !hasLos) && now - lastSeenTick > 40 && bot.medkits > 0) {
                healLeft = 60;                                    // safe enough: use a medkit
                mode = Mode.RETREAT;
                return;
            }
            if (target != null) {
                coverPos = findCover(target);
                coverUntil = now + 80 + bot.getRandom().nextInt(60);
                mode = coverPos != null ? Mode.COVER : Mode.RETREAT;
                return;
            }
        }
        if (armed && bot.mags <= 0 && Weapons.get().ammoInMagazine(bot) <= 0) {
            resupplyPoint = g.resupplyFor(bot);
            if (resupplyPoint != null) {
                mode = Mode.RESUPPLY;
                return;
            }
        }
        if (target == null || !hasLos) {
            reviveTarget = g.downedAllyFor(bot);
            if (reviveTarget != null) {
                mode = Mode.REVIVE;
                return;
            }
            lootTarget = g.lootFor(bot);
            if (lootTarget != null && (!armed || bot.mags < 4 || bot.medkits < 1)) {
                mode = Mode.LOOT;
                return;
            }
        }
        if (armed && target != null && hasLos && (recentlyHurt || hp < 0.6D)
                && bot.getRandom().nextDouble() < p.coverPreference()) {
            coverPos = findCover(target);
            if (coverPos != null) {
                coverUntil = now + 40 + bot.getRandom().nextInt(60);
                mode = Mode.COVER;
                return;
            }
        }
        if (mode == Mode.COVER && now < coverUntil) {
            return;                                               // stay behind cover until the peek time
        }
        mode = armed && target != null && hasLos ? Mode.ENGAGE : Mode.ADVANCE;
        if (mode == Mode.ADVANCE && target == null) {
            g.tryDeployForBot(bot);                               // Support BOTs place ammo boxes
        }
    }

    /** A nearby standing spot the threat cannot see (blocked line of sight) that BOTs can walk to. */
    private Vec3 findCover(LivingEntity threat) {
        Level level = bot.level();
        Vec3 threatEye = threat.getEyePosition();
        Vec3 best = null;
        double bestScore = -1.0D;
        for (int i = 0; i < 14; i++) {
            double ang = bot.getRandom().nextDouble() * Math.PI * 2.0D;
            double dist = 3.0D + bot.getRandom().nextDouble() * 9.0D;
            double x = bot.getX() + Math.cos(ang) * dist;
            double z = bot.getZ() + Math.sin(ang) * dist;
            BlockPos bp = BlockPos.containing(x, bot.getY(), z);
            if (!level.isEmptyBlock(bp) || !level.isEmptyBlock(bp.above()) || level.isEmptyBlock(bp.below())) {
                continue;
            }
            Vec3 eye = new Vec3(x, bp.getY() + 1.6D, z);
            BlockHitResult hit = level.clip(new ClipContext(threatEye, eye, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, threat));
            if (hit.getType() == HitResult.Type.MISS) {
                continue;                                         // still visible: not cover
            }
            double toBot = Math.sqrt((x - bot.getX()) * (x - bot.getX()) + (z - bot.getZ()) * (z - bot.getZ()));
            double toThreat = Math.sqrt((x - threat.getX()) * (x - threat.getX()) + (z - threat.getZ()) * (z - threat.getZ()));
            double score = 10.0D - toBot * 0.5D + (toThreat > 8.0D && toThreat < 35.0D ? 2.0D : 0.0D);
            if (score > bestScore) {
                bestScore = score;
                best = new Vec3(x, bp.getY(), z);
            }
        }
        if (best != null && bot.getNavigation().createPath(best.x, best.y, best.z, 0) == null) {
            return null;
        }
        return best;
    }

    // ------------------------------------------------------------------ navigation

    private void navigate(GameSession g, BotProfile p, int now) {
        switch (mode) {
            case ENGAGE -> {
                bot.setSprinting(false);
                bot.getNavigation().stop();                       // strafing is done every tick in act()
            }
            case COVER -> {
                if (coverPos != null) {
                    bot.getNavigation().moveTo(coverPos.x, coverPos.y, coverPos.z, 1.25D);
                }
                if (now >= coverUntil) {
                    mode = Mode.ADVANCE;
                }
            }
            case RETREAT -> {
                if (lastKnownPos != null) {
                    Vec3 away = bot.position().subtract(lastKnownPos).normalize().scale(12.0D).add(bot.position());
                    bot.getNavigation().moveTo(away.x, away.y, away.z, 1.3D);
                }
            }
            case REVIVE -> {
                if (reviveTarget != null && reviveTarget.isAlive()) {
                    bot.getNavigation().moveTo(reviveTarget, 1.2D);
                } else {
                    mode = Mode.ADVANCE;
                }
            }
            case RESUPPLY -> {
                if (resupplyPoint == null) {
                    mode = Mode.ADVANCE;
                } else if (bot.position().distanceToSqr(resupplyPoint) <= 9.0D) {
                    if (g.resupply(bot)) {
                        mode = Mode.ADVANCE;
                    }
                } else {
                    bot.getNavigation().moveTo(resupplyPoint.x, resupplyPoint.y, resupplyPoint.z, 1.2D);
                }
            }
            case LOOT -> {
                if (lootTarget == null || !lootTarget.isAlive()) {
                    mode = Mode.ADVANCE;
                } else if (bot.distanceToSqr(lootTarget) <= 4.0D) {
                    g.tryPickup(bot, lootTarget);
                    lootTarget = null;
                    mode = Mode.ADVANCE;
                } else {
                    bot.getNavigation().moveTo(lootTarget, 1.15D);
                }
            }
            default -> advance(g, p, now);
        }
    }

    private void advance(GameSession g, BotProfile p, int now) {
        Vec3 dest = null;
        if (now < bot.investigateUntil && bot.investigatePos != null && target == null) {
            dest = bot.investigatePos;                             // heard gunfire / got shot: go and look
        } else if (target == null && lastKnownPos != null && now - lastSeenTick < 80) {
            dest = lastKnownPos;                                   // search where the enemy was last seen
        }
        if (dest == null) {
            dest = g.orderFor(bot);                                // squad order from a ping
        }
        if (dest == null) {
            Vec3 leader = g.leaderPositionFor(bot);
            if (leader != null && bot.position().distanceToSqr(leader) > 22.0D * 22.0D && p.awareness() > 0.3D) {
                dest = leader;                                     // keep the squad together
            }
        }
        if (dest == null) {
            dest = g.destinationFor(bot);
        }
        if (dest != null) {
            bot.setSprinting(target == null);
            bot.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.0D);
        }
    }

    // ------------------------------------------------------------------ per-tick actions

    private void act(GameSession g, BotProfile p, int now) {
        if (mode == Mode.REVIVE && reviveTarget != null && reviveTarget.isAlive() && bot.distanceToSqr(reviveTarget) <= 4.0D) {
            bot.markReviving();                                    // medic BOT revives while standing next to the ally
            bot.getNavigation().stop();
            return;
        }
        if (reloadLeft > 0) {
            if (--reloadLeft == 0) {
                Weapons.get().refill(bot);
                bot.mags = Math.max(0, bot.mags - 1);
            }
            return;
        }
        if (target == null || !target.isAlive() || mode == Mode.COVER || mode == Mode.RETREAT) {
            return;
        }
        if (now >= losCheckAt) {
            hasLos = bot.hasLineOfSight(target);
            losCheckAt = now + 2;
        }
        if (!hasLos || !Weapons.get().holdsGun(bot)) {
            return;
        }

        boolean strafing = mode == Mode.ENGAGE && p.strafeSkill() > 0.05D;
        if (strafing) {
            if (now >= strafeUntil) {
                strafeDir = bot.getRandom().nextBoolean() ? 1 : -1;
                strafeUntil = now + 12 + bot.getRandom().nextInt(26);
            }
            bot.getMoveControl().strafe(0.0F, strafeDir * (float) (0.4D + 0.6D * p.strafeSkill()));
        }
        float error = p.aimErrorDegrees() * (strafing ? (float) (1.0D + 0.5D * p.strafeSkill()) : 1.0F);

        Vec3 aimPoint = target.position().add(0.0D, target.getBbHeight() * 0.6D, 0.0D);
        Vec3 eye = bot.getEyePosition();
        double dx = aimPoint.x - eye.x;
        double dy = aimPoint.y - eye.y;
        double dz = aimPoint.z - eye.z;
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F
                + (float) bot.getRandom().nextGaussian() * error;
        float pitch = (float) (-(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0D / Math.PI)))
                + (float) bot.getRandom().nextGaussian() * error;
        bot.setYRot(yaw);
        bot.setYHeadRot(yaw);
        bot.setXRot(pitch);

        if (reactionLeft > 0) {
            reactionLeft--;
            return;
        }
        if (pauseLeft > 0) {
            pauseLeft--;
            return;
        }
        FireResult result = Weapons.get().requestFire(bot, pitch, yaw);
        switch (result) {
            case SUCCESS -> {
                if (now % 10 == 0) {
                    g.noteGunfire(bot);                            // others nearby hear the shots
                }
                if (--burstLeft <= 0) {
                    burstLeft = p.burstShots();
                    pauseLeft = p.pauseTicks();
                }
            }
            case NO_AMMO -> {
                if (bot.mags > 0) {
                    reloadLeft = p.reloadTicks();
                } else {
                    decide(g, p, now);                             // no magazines left: look for ammo right away
                }
            }
            case NOT_DRAWN -> g.reequip(bot);
            default -> { }
        }
    }
}
