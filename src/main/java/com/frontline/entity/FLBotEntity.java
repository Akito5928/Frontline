package com.frontline.entity;

import com.frontline.bot.BotCombatGoal;
import com.frontline.bot.BotProfile;
import com.frontline.team.Team;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** FL's own humanoid combat entity (not a FakePlayer). Team and weapon are set by the match. */
public class FLBotEntity extends PathfinderMob {
    private Team team = Team.DEFENDERS;
    private BotProfile profile = BotProfile.normal();
    /** Server tick count of the last moment this BOT was reviving a downed ally. */
    public int lastReviveTick = -1000;

    public FLBotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.27D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new BotCombatGoal(this));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    public Team team() {
        return team;
    }

    public BotProfile profile() {
        return profile;
    }

    public void markReviving() {
        this.lastReviveTick = this.tickCount;
    }

    public void setProfile(BotProfile profile) {
        this.profile = profile;
    }

    /** Sets the team and gives team-coloured leather armor (cosmetic only). */
    public void setTeam(Team team) {
        this.team = team;
        int color = team == Team.ATTACKERS ? 0xFF8C00 : 0x2F6FDE;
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
