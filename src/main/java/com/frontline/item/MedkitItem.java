package com.frontline.item;

import com.frontline.game.GameManager;
import com.frontline.game.GameSession;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Healing item. Natural regeneration is off during a match, so this is how HP comes back. Heals 8 MC HP (= 40 FL HP). */
public class MedkitItem extends Item {
    private static final float HEAL_AMOUNT = 8.0F;

    public MedkitItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 60;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player.getHealth() >= player.getMaxHealth()) {
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide) {
            entity.heal(HEAL_AMOUNT);
        }
        if (!(entity instanceof Player p) || !p.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return stack;
    }

    /** Right-click a teammate to heal them instantly. */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (target.getHealth() >= target.getMaxHealth()) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide) {
            target.heal(HEAL_AMOUNT);
            GameSession session = GameManager.current();
            if (session != null && player instanceof ServerPlayer sp) {
                session.onHealedAlly(sp, target);
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }
}
