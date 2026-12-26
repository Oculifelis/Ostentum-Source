package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import com.fundamentum.thrown.ThrownWeaponItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.RegistryObject;

/**
 * Echorang, made from echo shards. It hits everything on the way out and again on the way home; the way home is silent
 * ({@code silent_return} in {@code fundamentum/thrown/echorang.json}) and mobs struck on it glow for {@code glow_ticks}
 * ({@code ostentum/weapon_tricks/echorang.json}).
 */
public final class EchoBoomerang {
    public static final RegistryObject<Item> BOOMERANG = Weapons.item("echorang", ThrownWeaponItem::new, p -> p.stacksTo(1)
        .durability(250).rarity(Rarity.UNCOMMON));

    static void init() {
        FEnchantments.listen("on_thrown_hit", EchoBoomerang::hit);
    }

    private static void hit(WeaponHook hook) {
        if ("return".equals(hook.mode) && hook.stack.is(BOOMERANG.get()) && hook.target instanceof LivingEntity target) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, WeaponTricks.get(BOOMERANG, "glow_ticks", 100), 0));
        }
    }

    private EchoBoomerang() {}
}
