package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.registries.RegistryObject;

/**
 * Sea Scythe, found only in ocean ruin and shipwreck chests. A mob it strikes is soaked: for {@code soak_ticks} it
 * counts as in water even on land, so it is slowed, its fire goes out, prismarine throwing knives hit it as if it were
 * in water and Impaling deals its bonus to it. Its sneak + use move is Fundamentum's crescent wave (the brine wave),
 * which also throws struck mobs off their mounts and back. Moves in {@code fundamentum/scythes/sea_scythe.json},
 * soak and wave numbers in {@code ostentum/weapon_tricks/sea_scythe.json}, chest chances in loot_modifiers/.
 */
public final class SeaScythe {
    static final Tier MATERIAL = new ForgeTier(2, 1200, 6.0F, 3.0F, 15, BlockTags.NEEDS_IRON_TOOL, () -> Ingredient.of(Items.IRON_INGOT));

    public static final RegistryObject<Item> SCYTHE = Weapons.item("sea_scythe", Item::new, p -> p.rarity(Rarity.RARE)
        .sword(MATERIAL, 3.0F, -2.9F));

    /** Soaked mobs and the game time their soaking ends. Server thread only. */
    private static final Map<LivingEntity, Long> SOAKED = new WeakHashMap<>();

    static void init() {
        FEnchantments.listen("on_scythe_hit", SeaScythe::waveHit);
        MinecraftForge.EVENT_BUS.addListener(SeaScythe::struck);
        MinecraftForge.EVENT_BUS.addListener(SeaScythe::impaling);
        MinecraftForge.EVENT_BUS.addListener(SeaScythe::tick);
    }

    /** Whether {@code entity} is in water or soaked by the sea scythe. */
    public static boolean wet(Entity entity) {
        if (entity.isInWater()) {
            return true;
        }
        Long until = entity instanceof LivingEntity living ? SOAKED.get(living) : null;
        return until != null && until > entity.level().getGameTime();
    }

    private static void struck(LivingDamageEvent event) {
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

    /**
     * Impaling's bonus on a soaked mob, the same 2.5 per level it gives to aquatic mobs (1.20.1's Impaling only helps
     * against {@link MobType#WATER}, so soaked mobs and mobs in water, which it ignores, get it here; aquatic mobs
     * always take it already). The weapon is the attacker's main-hand item.
     */
    private static void impaling(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || target.getMobType() == MobType.WATER || !wet(target)) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty()) {
            return;
        }
        int lvl = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.IMPALING, weapon);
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

    private static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SOAKED.isEmpty()) {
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
