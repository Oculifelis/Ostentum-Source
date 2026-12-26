package com.ostentum.weapon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The Engineer's Crossbow's special bolts (round ostentum-phase2-art-r1, option A). Only that crossbow loads them; they
 * fly and stick like arrows and drop back as themselves. Each adds its own effect to the mob it hits, with the numbers in
 * {@code ostentum/weapon_tricks/<bolt>.json}:
 * <ul>
 *   <li>Rope Bolt: yanks the target toward the shooter ({@code pull}, {@code lift}); bosses hold fast.</li>
 *   <li>Spark Bolt: a shock jumps from the target to {@code chain_count} more mobs in turn, each within
 *   {@code chain_radius} of the last, for {@code chain_damage}.</li>
 *   <li>Frost Bolt: Slowness ({@code slow_ticks}, {@code slow_amplifier}) and frost as from powder snow
 *   ({@code freeze_ticks}; 140 is fully frozen).</li>
 * </ul>
 */
public final class CrossbowBolts {
    public static final DeferredItem<Bolt> ROPE = Weapons.item("rope_bolt", Bolt::new, p -> p);
    public static final DeferredItem<Bolt> SPARK = Weapons.item("spark_bolt", Bolt::new, p -> p);
    public static final DeferredItem<Bolt> FROST = Weapons.item("frost_bolt", Bolt::new, p -> p);

    static final String TAG = "ostentum_bolt:";

    /** Any of the three bolts. */
    static final Predicate<ItemStack> BOLTS = stack -> stack.is(ROPE.get()) || stack.is(SPARK.get()) || stack.is(FROST.get());

    static void init() {
        NeoForge.EVENT_BUS.addListener(CrossbowBolts::impact);
    }

    /** A bolt is an arrow to the game, but not in #minecraft:arrows, so bows and other crossbows pass it by. */
    public static final class Bolt extends ArrowItem {
        Bolt(Properties properties) {
            super(properties);
        }
    }

    /** Marks a shot made from {@code ammo} with its bolt kind, so its hit knows what to do. */
    static void tag(Projectile shot, ItemStack ammo) {
        String kind = ammo.is(ROPE.get()) ? "rope" : ammo.is(SPARK.get()) ? "spark" : ammo.is(FROST.get()) ? "frost" : null;
        if (kind != null) {
            shot.addTag(TAG + kind);
        }
    }

    private static void impact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || !(arrow.level() instanceof ServerLevel level)
            || !(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)) {
            return;
        }
        String tag = arrow.entityTags().stream().filter(t -> t.startsWith(TAG)).findFirst().orElse(null);
        Entity owner = arrow.getOwner();
        if (tag == null || target == owner || BloomBow.friendly(owner, target)) {
            return;
        }
        switch (tag.substring(TAG.length())) {
            case "rope" -> Weapons.later(level, 1, () -> pull(level, owner, target));   // after the hit's own knockback
            case "spark" -> chain(level, owner, target);
            case "frost" -> chill(level, target);
            default -> { }
        }
    }

    /** Rope: the target is yanked toward the shooter. Returns whether it moved. */
    static boolean pull(ServerLevel level, Entity owner, LivingEntity target) {
        if (owner == null || !target.isAlive() || target.typeHolder().is(Tags.EntityTypes.BOSSES)) {
            return false;
        }
        Vec3 to = owner.position().subtract(target.position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 1.0E-4) {
            return false;
        }
        double hold = 1.0 - Math.min(1.0, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        to = to.normalize().scale(WeaponTricks.get(ROPE, "pull", 1.2) * hold);
        target.push(to.x, WeaponTricks.get(ROPE, "lift", 0.35) * hold, to.z);
        target.hurtMarked = true;
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 6, 0.2, 0.2, 0.2, 0.1);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, 0.8F);
        return hold > 0;
    }

    /** Spark: the shock jumps on from the target, one mob at a time. Returns the mobs it reached. */
    static List<LivingEntity> chain(ServerLevel level, Entity owner, LivingEntity target) {
        int hops = Math.max(0, WeaponTricks.get(SPARK, "chain_count", 2));
        double radius = WeaponTricks.get(SPARK, "chain_radius", 5.0);
        float damage = (float) WeaponTricks.get(SPARK, "chain_damage", 3.0);
        List<LivingEntity> hit = new ArrayList<>(List.of(target));
        LivingEntity from = target;
        Vec3 at = target.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0.15);
        for (int i = 0; i < hops; i++) {
            LivingEntity source = from;
            LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, source.getBoundingBox().inflate(radius),
                    e -> e.isAlive() && !hit.contains(e) && e != owner && !BloomBow.friendly(owner, e))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(source))).orElse(null);
            if (next == null) {
                break;
            }
            Vec3 to = next.getBoundingBox().getCenter();
            next.hurtServer(level, level.damageSources().lightningBolt(), damage);
            SpearArcs.send(level, source.getBoundingBox().getCenter(), to, SpearArcs.HOP);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 12, 0.3, 0.3, 0.3, 0.15);
            hit.add(next);
            from = next;
        }
        level.playSound(null, target.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.8F);
        return hit.subList(1, hit.size());
    }

    /** Frost: slowed, and frozen as if from powder snow. */
    static void chill(ServerLevel level, LivingEntity target) {
        int ticks = WeaponTricks.get(FROST, "slow_ticks", 80);
        if (ticks > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, Math.max(0, WeaponTricks.get(FROST, "slow_amplifier", 2))));
        }
        if (target.canFreeze()) {
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), WeaponTricks.get(FROST, "freeze_ticks", 200)));
        }
        level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.5), target.getZ(), 16, 0.3, 0.4, 0.3, 0.02);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private CrossbowBolts() {}
}
