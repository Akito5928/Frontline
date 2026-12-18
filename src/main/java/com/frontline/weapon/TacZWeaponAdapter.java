package com.frontline.weapon;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The only class that imports TACZ. Based on the TACZ API found in com.tacz.guns.api (verified from source). */
public final class TacZWeaponAdapter implements WeaponAdapter {

    @Override
    public Optional<WeaponInfo> getWeaponInfo(ResourceLocation id) {
        Optional<CommonGunIndex> index = TimelessAPI.getCommonGunIndex(id);
        return index.map(i -> new WeaponInfo(id, i.getGunData().getAmmoId(), i.getGunData().getAmmoAmount()));
    }

    @Override
    public ItemStack createGun(ResourceLocation id) {
        Optional<WeaponInfo> info = getWeaponInfo(id);
        if (info.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return GunItemBuilder.create()
                .setId(id)
                .setAmmoCount(info.get().magazineSize())
                .setAmmoInBarrel(true)
                .build();
    }

    @Override
    public List<ItemStack> createAmmo(ResourceLocation gunId, int stacks) {
        List<ItemStack> result = new ArrayList<>();
        Optional<WeaponInfo> info = getWeaponInfo(gunId);
        if (info.isEmpty()) {
            return result;
        }
        for (int i = 0; i < stacks; i++) {
            ItemStack ammo = AmmoItemBuilder.create().setId(info.get().ammoId()).setCount(30).build();
            if (!ammo.isEmpty()) {
                result.add(ammo);
            }
        }
        return result;
    }

    @Override
    public void equip(LivingEntity entity, ResourceLocation gunId) {
        ItemStack gun = createGun(gunId);
        if (gun.isEmpty()) {
            return;
        }
        entity.setItemSlot(EquipmentSlot.MAINHAND, gun);
        IGunOperator.fromLivingEntity(entity).draw(entity::getMainHandItem);
    }

    @Override
    public FireResult requestFire(LivingEntity entity, float pitch, float yaw) {
        IGunOperator operator = IGunOperator.fromLivingEntity(entity);
        ShootResult result = operator.shoot(() -> pitch, () -> yaw);
        if (result == ShootResult.NEED_BOLT) {
            operator.bolt();                       // bolt-action rifles: cycle the bolt, shoot next time
            return FireResult.NOT_READY;
        }
        return switch (result) {
            case SUCCESS -> FireResult.SUCCESS;
            case COOL_DOWN -> FireResult.COOLDOWN;
            case NO_AMMO -> FireResult.NO_AMMO;
            case NOT_DRAW -> FireResult.NOT_DRAWN;
            case IS_DRAWING, IS_RELOADING, IS_BOLTING, IS_MELEE, IS_SPRINTING -> FireResult.NOT_READY;
            default -> FireResult.FAILED;
        };
    }

    @Override
    public void refill(LivingEntity entity) {
        ItemStack stack = entity.getMainHandItem();
        if (stack.getItem() instanceof IGun iGun) {
            ResourceLocation id = iGun.getGunId(stack);
            getWeaponInfo(id).ifPresent(info -> {
                iGun.setCurrentAmmoCount(stack, info.magazineSize());
                iGun.setBulletInBarrel(stack, true);
            });
        }
    }

    @Override
    public int ammoInMagazine(LivingEntity entity) {
        ItemStack stack = entity.getMainHandItem();
        return stack.getItem() instanceof IGun iGun ? iGun.getCurrentAmmoCount(stack) : 0;
    }

    @Override
    public void giveLoadout(Player player, ResourceLocation primary, ResourceLocation secondary, List<String> attachments) {
        player.getInventory().clearContent();
        ItemStack p = createGun(primary);
        if (!p.isEmpty()) {
            installAttachments(p, attachments);
            player.getInventory().setItem(0, p);
            for (ItemStack a : createAmmo(primary, 3)) {
                player.getInventory().add(a);
            }
        }
        if (secondary != null) {
            ItemStack s = createGun(secondary);
            if (!s.isEmpty()) {
                player.getInventory().setItem(1, s);
                for (ItemStack a : createAmmo(secondary, 1)) {
                    player.getInventory().add(a);
                }
            }
        }
        player.getInventory().selected = 0;
    }

    private void installAttachments(ItemStack gun, List<String> attachments) {
        if (!(gun.getItem() instanceof IGun iGun)) {
            return;
        }
        for (String a : attachments) {
            ResourceLocation id = ResourceLocation.tryParse(a);
            if (id == null) {
                continue;
            }
            ItemStack attachment = AttachmentItemBuilder.create().setId(id).build();
            if (!attachment.isEmpty() && iGun.allowAttachment(gun, attachment)) {
                iGun.installAttachment(gun, attachment);
            }
        }
    }

    @Override
    public Optional<ResourceLocation> gunIdOf(ItemStack stack) {
        return stack.getItem() instanceof IGun iGun ? Optional.of(iGun.getGunId(stack)) : Optional.empty();
    }

    @Override
    public boolean holdsGun(LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof IGun;
    }
}
