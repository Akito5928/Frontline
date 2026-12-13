package com.frontline.weapon;

import net.minecraftforge.fml.ModList;

/** Access point for the weapon adapter. TACZ classes are only touched when TACZ is present. */
public final class Weapons {
    private static WeaponAdapter adapter;

    private Weapons() {}

    public static boolean isAvailable() {
        return ModList.get().isLoaded("tacz");
    }

    public static WeaponAdapter get() {
        if (adapter == null) {
            if (!isAvailable()) {
                throw new IllegalStateException("TACZ is not loaded");
            }
            adapter = new TacZWeaponAdapter();
        }
        return adapter;
    }
}
