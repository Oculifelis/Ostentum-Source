package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Amethyst Scythe, crafted. A scythe hit landed as a critical (falling, like a vanilla crit) shatters: the target takes
 * extra damage and amethyst shards burst off it into everything else close by. Numbers in
 * {@code ostentum/weapon_tricks/amethyst_scythe.json}.
 */
public final class AmethystScythe {
    static final Tier MATERIAL = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 450, 6.0F, 2.5F, 20, () -> Ingredient.of(Items.IRON_INGOT));

    public static final DeferredItem<Item> SCYTHE = Weapons.item("amethyst_scythe", Item::new, p -> p.sword(MATERIAL, 3.0F, -2.9F));

    static void init() {
        FEnchantments.listen("on_scythe_hit", AmethystScythe::hit);
    }

    /** Vanilla's crit test: falling, not on the ground, a ladder or in water, not riding. */
    static boolean critical(LivingEntity user) {
        return user.fallDistance > 0 && !user.onGround() && !user.onClimbable() && !user.isInWater() && !user.isPassenger();
    }

    private static void hit(WeaponHook hook) {
        if (!hook.stack.is(SCYTHE.get()) || !(hook.target instanceof LivingEntity target) || !critical(hook.user)) {
            return;
        }
        hook.damage *= (float) WeaponTricks.get(SCYTHE, "crit_multiplier", 1.5);
        double r = WeaponTricks.get(SCYTHE, "shard_radius", 2.5);
        float shard = (float) WeaponTricks.get(SCYTHE, "shard_damage", 3.0);
        AABB box = target.getBoundingBox().inflate(r);
        for (LivingEntity near : hook.level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e != target && e != hook.user && e.isAlive() && !e.isAlliedTo(hook.user))) {
            near.hurt(hook.level.damageSources().mobAttack(hook.user), shard);
        }
        hook.level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.AMETHYST_SHARD)),
            target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 24, 0.3, 0.3, 0.3, 0.2);
        hook.level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    private AmethystScythe() {}
}
