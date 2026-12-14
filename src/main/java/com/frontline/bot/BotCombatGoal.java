package com.frontline.bot;

import com.frontline.entity.FLBotEntity;
import com.frontline.game.FrontlineGame;
import com.frontline.weapon.FireResult;
import com.frontline.weapon.Weapons;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Basic BOT brain: perception on a slow cadence, navigation toward the objective, and burst fire
 * at an enemy it can actually see (line of sight, no wall-hacks). Scheduling values come from BotProfile.
 */
public class BotCombatGoal extends Goal {
    private static final double SIGHT_RANGE = 48.0D;

    private final FLBotEntity bot;

    private LivingEntity target;
    private Entity reviveTarget;
    private int perceptionCd;
    private int navigationCd;
    private int reactionLeft;
    private int burstLeft = 5;
    private int pauseLeft;
    private int reloadLeft;

    public BotCombatGoal(FLBotEntity bot) {
        this.bot = bot;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return FrontlineGame.get() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void tick() {
        FrontlineGame game = FrontlineGame.get();
        if (game == null || !game.isCombatActive()) {
            return;
        }
        BotProfile profile = bot.profile();

        // Perception (slow cadence)
        if (--perceptionCd <= 0) {
            perceptionCd = profile.perceptionTicks();
            LivingEntity found = game.findEnemy(bot, SIGHT_RANGE);
            if (found != target) {
                target = found;
                reactionLeft = found == null ? 0 : profile.reactionTicks();
            }
        }
        if (target != null && (!target.isAlive() || !bot.hasLineOfSight(target))) {
            target = null;
        }

        // Navigation (slow cadence): hold position while engaged, otherwise go to the objective
        if (--navigationCd <= 0) {
            navigationCd = profile.navigationTicks();
            if (target == null) {
                reviveTarget = game.downedAllyFor(bot);
                if (reviveTarget != null) {
                    bot.getNavigation().moveTo(reviveTarget, 1.15D);
                } else {
                    Vec3 dest = game.destinationFor(bot);
                    if (dest != null) {
                        bot.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.0D);
                    }
                }
            } else {
                reviveTarget = null;
                bot.getNavigation().stop();
            }
        }
        if (target == null && reviveTarget != null && reviveTarget.isAlive() && bot.distanceToSqr(reviveTarget) <= 4.0D) {
            bot.markReviving();   // medic BOT revives a downed ally while standing next to them
            bot.getNavigation().stop();
        }

        // Simulated reload
        if (reloadLeft > 0) {
            if (--reloadLeft == 0) {
                Weapons.get().refill(bot);
            }
            return;
        }
        if (target == null) {
            return;
        }

        // Aim and shoot
        Vec3 aimPoint = target.position().add(0.0D, target.getBbHeight() * 0.6D, 0.0D);
        Vec3 eye = bot.getEyePosition();
        double dx = aimPoint.x - eye.x;
        double dy = aimPoint.y - eye.y;
        double dz = aimPoint.z - eye.z;
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F
                + (float) bot.getRandom().nextGaussian() * profile.aimErrorDegrees();
        float pitch = (float) (-(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0D / Math.PI)))
                + (float) bot.getRandom().nextGaussian() * profile.aimErrorDegrees();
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
                if (--burstLeft <= 0) {
                    burstLeft = profile.burstShots();
                    pauseLeft = profile.pauseTicks();
                }
            }
            case NO_AMMO -> reloadLeft = profile.reloadTicks();
            case NOT_DRAWN -> game.reequip(bot);
            default -> { }
        }
    }
}
