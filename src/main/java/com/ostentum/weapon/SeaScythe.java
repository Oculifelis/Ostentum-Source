package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Sea Scythe, found only in ocean ruin and shipwreck chests. A mob it strikes is soaked: for {@code soak_ticks} it
 * counts as in water even on land, so it is slowed, its fire goes out, prismarine throwing knives hit it as if it were
 * in water and Impaling deals its bonus to it. Its sneak + use move is Fundamentum's crescent wave (the brine wave),
 * which also throws struck mobs off their mounts and back. Moves in {@code fundamentum/scythes/sea_scythe.json},
 * soak and wave numbers in {@code ostentum/weapon_tricks/sea_scythe.json}, chest chances in loot_modifiers/.
 */
public final class SeaScythe {
    static final Tier MATERIAL = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 1200, 6.0F, 3.0F, 15, () -> Ingredient.of(Items.IRON_INGOT));

    public static final DeferredItem<Item> SCYTHE = Weapons.item("sea_scythe", Item::new, p -> p.rarity(Rarity.RARE)
        .sword(MATERIAL, 3.0F, -2.9F));

    /** Soaked mobs and the game time their soaking ends. Server thread only. */
    private static final Map<LivingEntity, Long> SOAKED = new WeakHashMap<>();

    static void init() {
        FEnchantments.listen("on_scythe_hit", SeaScythe::waveHit);
        NeoForge.EVENT_BUS.addListener(SeaScythe::struck);
        NeoForge.EVENT_BUS.addListener(SeaScythe::impaling);
        NeoForge.EVENT_BUS.addListener(SeaScythe::tick);
    }

    /** Whether {@code entity} is in water or soaked by the sea scythe. */
    public static boolean wet(Entity entity) {
        if (entity.isInWater()) {
            return true;
        }
        Long until = entity instanceof LivingEntity living ? SOAKED.get(living) : null;
        return until != null && until > entity.level().getGameTime();
    }

    private static void struck(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        if (!(event.getEntity().level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity attacker)
            || source.getDirectEntity() != attacker || !attacker.getMainHandItem().is(SCYTHE.get())) {
            return;
        }
        soak(level, event.getEntity());
    }

    static void soak(ServerLevel level, LivingEntity target) {
        int ticks = WeaponTricks.get(SCYTHE, "soak_ticks", 200);
        SOAKED.put(target, level.getGameTime() + ticks);
        target.clearFire();
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, WeaponTricks.get(SCYTHE, "slow_amplifier", 0)));
        level.sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 12,
            target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.1);
    }

    /** Impaling's bonus on a soaked mob, the same 2.5 per level it gives in water (mobs that always take it are left alone). */
    private static void impaling(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        ItemStack weapon = event.getSource().getWeaponItem();
        if (weapon == null || weapon.isEmpty() || target.getType().builtInRegistryHolder().is(EntityTypeTags.SENSITIVE_TO_IMPALING) || target.isInWater()
            || !wet(target)) {
            return;
        }
        Holder<Enchantment> impaling = target.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.IMPALING);
        int lvl = EnchantmentHelper.getItemEnchantmentLevel(impaling, weapon);
        if (lvl > 0) {
            event.setAmount(event.getAmount() + (float) (WeaponTricks.get(SCYTHE, "impaling_per_level", 2.5) * lvl));
        }
    }

    /** The brine wave: struck mobs come off whatever they ride and are thrown back from the wielder. */
    private static void waveHit(WeaponHook hook) {
        if (!"crescent_wave".equals(hook.mode) || !hook.stack.is(SCYTHE.get()) || !(hook.target instanceof LivingEntity target)) {
            return;
        }
        target.stopRiding();
        Vec3 away = target.position().subtract(hook.user.position()).multiply(1, 0, 1);
        if (away.lengthSqr() > 1.0E-4) {
            away = away.normalize().scale(WeaponTricks.get(SCYTHE, "wave_knockback", 1.0));
            target.push(away.x, WeaponTricks.get(SCYTHE, "wave_lift", 0.3), away.z);
            target.hurtMarked = true;
        }
    }

    private static void tick(ServerTickEvent.Post event) {
        if (SOAKED.isEmpty()) {
            return;
        }
        for (Iterator<Map.Entry<LivingEntity, Long>> it = SOAKED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Long> e = it.next();
            LivingEntity mob = e.getKey();
            if (mob == null || !mob.isAlive() || !(mob.level() instanceof ServerLevel level) || level.getGameTime() >= e.getValue()) {
                it.remove();
                continue;
            }
            if (mob.isOnFire()) {
                mob.clearFire();
            }
            if (level.getGameTime() % 5 == 0) {
                level.sendParticles(ParticleTypes.DRIPPING_WATER, mob.getX(), mob.getY() + mob.getBbHeight() * 0.8, mob.getZ(), 2,
                    mob.getBbWidth() * 0.3, mob.getBbHeight() * 0.2, mob.getBbWidth() * 0.3, 0.0);
            }
        }
    }

    private SeaScythe() {}
}
