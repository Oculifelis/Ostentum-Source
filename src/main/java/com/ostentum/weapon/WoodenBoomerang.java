package com.ostentum.weapon;

import com.fundamentum.thrown.ThrownWeaponItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;

/**
 * Wooden Boomerang, crafted from planks and sticks. A plain Fundamentum boomerang: thrown, it curves back to the
 * thrower ({@code #fundamentum:boomerangs}, numbers in {@code fundamentum/thrown/wooden_boomerang.json}).
 */
public final class WoodenBoomerang {
    public static final RegistryObject<Item> BOOMERANG = Weapons.item("wooden_boomerang", ThrownWeaponItem::new, p -> p.stacksTo(1)
        .durability(120));

    static void init() { }

    private WoodenBoomerang() {}
}
