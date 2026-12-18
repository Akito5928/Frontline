package com.frontline.registry;

import com.frontline.FrontLineMod;
import com.frontline.item.ArmorPlateItem;
import com.frontline.item.DeployableItem;
import com.frontline.item.MedkitItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, FrontLineMod.MOD_ID);

    public static final RegistryObject<Item> MEDKIT = ITEMS.register("medkit",
            () -> new MedkitItem(new Item.Properties().stacksTo(8)));
    public static final RegistryObject<Item> ARMOR_PLATE = ITEMS.register("armor_plate",
            () -> new ArmorPlateItem(new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> SANDBAGS = ITEMS.register("sandbags",
            () -> new DeployableItem("sandbags", new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> BARRICADE = ITEMS.register("barricade",
            () -> new DeployableItem("barricade", new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> AMMO_BOX = ITEMS.register("ammo_box",
            () -> new DeployableItem("ammo_box", new Item.Properties().stacksTo(4)));
    public static final RegistryObject<Item> MED_STATION = ITEMS.register("med_station",
            () -> new DeployableItem("med_station", new Item.Properties().stacksTo(4)));

    private ModItems() {}
}
