package com.ostentum.weapon;

import com.fundamentum.flail.FlailHit;
import com.fundamentum.flail.FlailHooks;
import com.fundamentum.flail.FlailSim;
import com.fundamentum.flail.Flails;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Comet Flail, sold only by the wandering trader (its rare trades). A head hit during a full spin bursts: extra damage,
 * a hard knockback away from the player and a shower of sparks. Physics and damage in
 * {@code fundamentum/flails/comet_flail.json}, the burst in {@code ostentum/weapon_tricks/comet_flail.json}.
 */
public final class CometFlail {
    static final Tier MATERIAL = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 800, 6.0F, 3.0F, 15, () -> Ingredient.of(Items.IRON_INGOT));

    public static final DeferredItem<Item> FLAIL = Weapons.item("comet_flail", Item::new, p -> p.rarity(Rarity.RARE)
        .sword(MATERIAL, 3.0F, -3.0F));

    static void init() {
        Flails.hooks(FLAIL.getId(), new FlailHooks() {
            @Override
            public void hit(FlailHit hit) {
                burst(hit);
            }
        });
    }

    private static void burst(FlailHit hit) {
        if (hit.mode != FlailSim.Mode.SPIN || hit.charge < WeaponTricks.get(FLAIL, "min_charge", 0.95)) {
            return;
        }
        hit.damage *= (float) WeaponTricks.get(FLAIL, "damage_multiplier", 1.5);
        LivingEntity target = hit.target;
        Vec3 away = target.position().subtract(hit.player.position()).multiply(1, 0, 1);
        if (away.lengthSqr() > 1.0E-4) {
            away = away.normalize().scale(WeaponTricks.get(FLAIL, "knockback", 1.2));
            target.push(away.x, WeaponTricks.get(FLAIL, "lift", 0.35), away.z);
            target.hurtMarked = true;
        }
        ServerLevel level = hit.player.serverLevel();
        Vec3 c = hit.contact;
        level.sendParticles(ParticleTypes.FIREWORK, c.x, c.y, c.z, 20, 0.2, 0.2, 0.2, 0.25);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 12, 0.3, 0.3, 0.3, 0.4);
        level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 8, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0F, 0.9F);
    }

    private CometFlail() {}
}
