package com.ostentum.weapon;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Abyssal Trident (trident + heart of the sea). Where it lands it leaves a drowning field for {@link #FIELD} ticks: mobs
 * inside lose air even on land, and drown when it runs out (those that breathe water are spared). It also slows Elder
 * Guardians and Wardens, in the field and on a hit.
 */
public final class AbyssalTrident {
    public static final DeferredHolder<EntityType<?>, EntityType<Thrown>> THROWN = WeaponTrident.type("abyssal_trident", Thrown::new);
    public static final DeferredItem<WeaponTrident.Item> TRIDENT = Weapons.item("abyssal_trident",
        p -> new WeaponTrident.Item(p, THROWN), WeaponTrident::props);

    public static final int FIELD = 100;
    static final double RADIUS = 3.5;
    /** Air taken each tick, on top of what the game itself does (on land it gives 4 back a tick). */
    static final int DRAIN = 9;

    record Field(ServerLevel level, Vec3 at, Entity owner, long until) {}

    private static final List<Field> FIELDS = new ArrayList<>();

    static void clearState() {
        FIELDS.clear();
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(AbyssalTrident::fields);
    }

    public static final class Thrown extends WeaponTrident.Thrown {
        public Thrown(EntityType<? extends Thrown> type, Level level) {
            super(type, level);
        }

        @Override
        net.minecraft.world.item.Item item() {
            return TRIDENT.get();
        }

        @Override
        void land(ServerLevel level) {
            field(level, position(), getOwner());
        }

        @Override
        protected void onHitEntity(EntityHitResult hit) {
            if (hit.getEntity() instanceof LivingEntity living && heavy(living)) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
            }
            super.onHitEntity(hit);
        }
    }

    static boolean heavy(LivingEntity entity) {
        return entity.getType() == EntityTypes.ELDER_GUARDIAN || entity.getType() == EntityTypes.WARDEN;
    }

    public static void field(ServerLevel level, Vec3 at, Entity owner) {
        FIELDS.add(new Field(level, at, owner, level.getGameTime() + FIELD));
        level.playSound(null, net.minecraft.core.BlockPos.containing(at), com.ostentum.OstentumSounds.ABYSSAL_FIELD.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        SeaFx.abyssOpen(level, at, RADIUS);
    }

    private static void fields(ServerTickEvent.Post event) {
        for (Iterator<Field> it = FIELDS.iterator(); it.hasNext(); ) {
            Field field = it.next();
            ServerLevel level = field.level();
            if (level.getGameTime() > field.until()) {
                it.remove();
                continue;
            }
            if (level.getGameTime() % 4 == 0) {
                SeaFx.abyssField(level, field.at(), RADIUS, level.getGameTime());
            }
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(field.at(), field.at()).inflate(RADIUS, 2.0, RADIUS))) {
                if (living == field.owner() || living.distanceToSqr(field.at()) > RADIUS * RADIUS + 4) {
                    continue;
                }
                if (heavy(living)) {
                    living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20, 2));
                }
                drown(level, living);
                if (level.getGameTime() % 4 == 0 && !breathesWater(living)) {
                    SeaFx.drowning(level, living);
                }
            }
        }
    }

    /** One tick of the field on {@code living}. */
    public static void drown(ServerLevel level, LivingEntity living) {
        if (breathesWater(living) || living instanceof Player player && player.getAbilities().invulnerable) {
            return;
        }
        int air = living.getAirSupply() - DRAIN;
        if (air <= -20) {
            air = 0;
            living.hurtServer(level, level.damageSources().drown(), 2.0F);
        }
        living.setAirSupply(air);
    }

    private static boolean breathesWater(LivingEntity living) {
        return living.canBreatheUnderwater() || net.minecraft.world.effect.MobEffectUtil.hasWaterBreathing(living);
    }

    private AbyssalTrident() {}
}
