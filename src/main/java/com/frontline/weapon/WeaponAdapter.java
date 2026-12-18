package com.frontline.weapon;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/** FL's weapon abstraction. Game modes and BOTs only talk to this interface, never to TACZ directly. */
public interface WeaponAdapter {
    Optional<WeaponInfo> getWeaponInfo(ResourceLocation id);

    default boolean validateWeapon(ResourceLocation id) {
        return getWeaponInfo(id).isPresent();
    }

    /** Builds a loaded gun stack, or empty if the id does not exist. */
    ItemStack createGun(ResourceLocation id);

    List<ItemStack> createAmmo(ResourceLocation gunId, int stacks);

    /** Equip the gun in the entity's main hand and draw it (used for BOTs). */
    void equip(LivingEntity entity, ResourceLocation gunId);

    FireResult requestFire(LivingEntity entity, float pitch, float yaw);

    /** Refill the magazine of the gun in main hand (simplified BOT reload). */
    void refill(LivingEntity entity);

    int ammoInMagazine(LivingEntity entity);

    /** Gives primary (with the requested attachments that this gun accepts), secondary and ammo. */
    void giveLoadout(Player player, ResourceLocation primary, ResourceLocation secondary, List<String> attachments);

    /** The weapon id if the stack is a gun. */
    Optional<ResourceLocation> gunIdOf(ItemStack stack);

    boolean holdsGun(LivingEntity entity);
}
