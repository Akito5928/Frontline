package com.frontline.item;

import com.frontline.game.GameManager;
import com.frontline.game.GameSession;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Armor plate: adds armor (FL scale) after a short use time. Only works inside a match. */
public class ArmorPlateItem extends Item {
    public static final int ARMOR_AMOUNT = 25;

    public ArmorPlateItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 40;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer sp) {
            GameSession session = GameManager.current();
            if (session != null && session.addArmor(sp, ARMOR_AMOUNT) && !sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }
}
