package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import com.fundamentum.thrown.ThrownWeaponItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Shulkerang, made from shulker shells. On the way out it steers toward the nearest hostile mob like a shulker bullet
 * ({@code seek} in {@code fundamentum/thrown/shulkerang.json}); the mob it hits floats up for {@code levitate_ticks}
 * ({@code ostentum/weapon_tricks/shulkerang.json}) while it flies home.
 */
public final class ShulkerBoomerang {
    public static final DeferredItem<Item> BOOMERANG = Weapons.item("shulkerang", ThrownWeaponItem::new, p -> p.stacksTo(1)
        .durability(400).rarity(Rarity.RARE));

    static void init() {
        FEnchantments.listen("on_thrown_hit", ShulkerBoomerang::hit);
    }

    private static void hit(WeaponHook hook) {
        if ("out".equals(hook.mode) && hook.stack.is(BOOMERANG.get()) && hook.target instanceof LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, WeaponTricks.get(BOOMERANG, "levitate_ticks", 40), 0));
        }
    }

    private ShulkerBoomerang() {}
}
