package com.frontline.entity;

import com.frontline.bot.BotCombatGoal;
import com.frontline.bot.BotProfile;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** FL's own humanoid combat entity (not a FakePlayer). Team, profile and supplies are set by the match session. */
public class FLBotEntity extends PathfinderMob {
    private int teamIndex;
    private BotProfile profile = BotProfile.normal();

    /** Magazines left. Reloading uses one; at zero the BOT looks for a resupply. */
    public int mags = 6;
    public int medkits = 2;
    /** Server tick count of the last moment this BOT was reviving a downed ally. */
    public int lastReviveTick = -1000;
    public int lastDeployTick = -100000;

    /** Where the BOT heard gunfire (it walks there to look), until the given tick count. */
    public Vec3 investigatePos;
    public int investigateUntil;
    /** Who shot this BOT most recently (it turns to deal with them), until the given tick count. */
    public LivingEntity alertTarget;
    public int alertUntil;

    public FLBotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.27D)
                .add(Attributes.FOLLOW_RANGE, 96.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new BotCombatGoal(this));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    public int teamIndex() {
        return teamIndex;
    }

    public BotProfile profile() {
        return profile;
    }

    public void setProfile(BotProfile profile) {
        this.profile = profile;
    }

    public void markReviving() {
        this.lastReviveTick = this.tickCount;
    }

    public void investigate(Vec3 pos, int ticks) {
        this.investigatePos = pos;
        this.investigateUntil = this.tickCount + ticks;
    }

    public void alertTo(LivingEntity attacker, int ticks) {
        this.alertTarget = attacker;
        this.alertUntil = this.tickCount + ticks;
    }

    /** Sets the team and gives faction-coloured leather armor (cosmetic only). Colour is 0xRRGGBB. */
    public void setTeam(int teamIndex, int color) {
        this.teamIndex = teamIndex;
        dress(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET), color);
        dress(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE), color);
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    private void dress(EquipmentSlot slot, ItemStack stack, int color) {
        ((DyeableLeatherItem) stack.getItem()).setColor(stack, color);
        this.setItemSlot(slot, stack);
        this.setDropChance(slot, 0.0F);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
