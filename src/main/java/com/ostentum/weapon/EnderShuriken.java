package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import com.fundamentum.thrown.ThrownWeaponItem;
import com.ostentum.Ostentum;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Ender Shuriken, thrown from a stack. A living thing it hits blinks away the way an enderman does: a random spot up to
 * {@code range} blocks off, tried {@code tries} times. Mobs in {@code #ostentum:ender_shuriken_immune} (bosses) stay put.
 * Numbers in {@code ostentum/weapon_tricks/ender_shuriken.json}, throw numbers in {@code fundamentum/thrown/ender_shuriken.json}.
 */
public final class EnderShuriken {
    public static final DeferredItem<Item> SHURIKEN = Weapons.item("ender_shuriken", ThrownWeaponItem::new, p -> p.stacksTo(16)
        .rarity(Rarity.UNCOMMON));

    public static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE, Ostentum.id("ender_shuriken_immune"));

    static void init() {
        FEnchantments.listen("on_thrown_hit", EnderShuriken::hit);
    }

    private static void hit(WeaponHook hook) {
        if (!hook.stack.is(SHURIKEN.get()) || !(hook.target instanceof LivingEntity target) || target.getType().builtInRegistryHolder().is(IMMUNE)) {
            return;
        }
        ServerLevel level = hook.level;
        double range = WeaponTricks.get(SHURIKEN, "range", 16.0);
        int tries = WeaponTricks.get(SHURIKEN, "tries", 16);
        // a tick later, so the hit's damage and knockback land where it was struck
        Weapons.later(level, 1, () -> {
            if (target.isAlive()) {
                blink(level, target, range, tries);
            }
        });
    }

    /** The enderman's random teleport: a spot within {@code range} sideways and half that up or down. */
    static boolean blink(ServerLevel level, LivingEntity target, double range, int tries) {
        RandomSource random = target.getRandom();
        double fromX = target.getX(), fromY = target.getY(), fromZ = target.getZ();
        for (int i = 0; i < tries; i++) {
            double x = fromX + (random.nextDouble() - 0.5) * 2 * range;
            double y = fromY + (random.nextDouble() - 0.5) * range;
            double z = fromZ + (random.nextDouble() - 0.5) * 2 * range;
            if (target.randomTeleport(x, y, z, true, state -> false)) {
                level.playSound(null, fromX, fromY, fromZ, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.0F);
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.0F);
                return true;
            }
        }
        return false;
    }

    private EnderShuriken() {}
}
