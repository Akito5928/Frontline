package com.frontline.weapon;

import net.minecraft.resources.ResourceLocation;

public record WeaponInfo(ResourceLocation id, ResourceLocation ammoId, int magazineSize) {
}
