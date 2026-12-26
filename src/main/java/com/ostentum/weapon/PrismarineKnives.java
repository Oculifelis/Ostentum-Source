package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import com.fundamentum.thrown.ThrownWeaponItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Prismarine Throwing Knives, crafted from prismarine shards and thrown from a stack. They are in
 * {@code #fundamentum:thrown/no_water_drag}, so they fly as fast underwater as in air, and they hit a target in water
 * twice as hard ({@code ostentum/weapon_tricks/prismarine_throwing_knives.json}). Throw numbers in
 * {@code fundamentum/thrown/prismarine_throwing_knives.json}.
 */
public final class PrismarineKnives {
    public static final DeferredItem<Item> KNIVES = Weapons.item("prismarine_throwing_knives", ThrownWeaponItem::new, p -> p.stacksTo(16));

    static void init() {
        FEnchantments.listen("on_thrown_hit", PrismarineKnives::hit);
    }

    private static void hit(WeaponHook hook) {
        if (hook.stack.is(KNIVES.get()) && hook.target != null && SeaScythe.wet(hook.target)) {
            hook.damage *= (float) WeaponTricks.get(KNIVES, "water_multiplier", 2.0);
        }
    }

    private PrismarineKnives() {}
}
