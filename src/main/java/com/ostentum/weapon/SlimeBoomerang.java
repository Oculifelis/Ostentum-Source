package com.ostentum.weapon;

import com.fundamentum.thrown.ThrownWeaponItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;

/**
 * Slimarang, made from slime balls. Instead of turning at a set distance it bounces off blocks up to five times, a
 * little faster after each, and flies home after the last ({@code bounces} and {@code bounce_speedup} in
 * {@code fundamentum/thrown/slimarang.json}).
 */
public final class SlimeBoomerang {
    public static final RegistryObject<Item> BOOMERANG = Weapons.item("slimarang", ThrownWeaponItem::new, p -> p.stacksTo(1)
        .durability(250));

    static void init() { }

    private SlimeBoomerang() {}
}
