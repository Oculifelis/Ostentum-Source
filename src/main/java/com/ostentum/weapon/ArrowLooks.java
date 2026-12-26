package com.ostentum.weapon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * The own arrows of the Bloom Bow, Voidstring Bow and Bastion Crossbow (2.0.0). From the first shot these shoot plain
 * arrows as their own 3D arrow (Fundamentum's Arrow3DRenderer). Only the look changes: the arrow is still a vanilla
 * arrow in every way, tipped effects, pickup and damage included. Spectral and modded arrows keep their own.
 */
public final class ArrowLooks {
    public static final DeferredHolder<EntityType<?>, EntityType<LookArrow>> BLOOM = type("bloom_arrow");
    public static final DeferredHolder<EntityType<?>, EntityType<LookArrow>> VOIDSTRING = type("voidstring_arrow");
    public static final DeferredHolder<EntityType<?>, EntityType<LookArrow>> BASTION = type("bastion_bolt");

    private static DeferredHolder<EntityType<?>, EntityType<LookArrow>> type(String name) {
        return Weapons.ENTITIES.registerEntityType(name, LookArrow::new, MobCategory.MISC, b -> b.sized(0.5F, 0.5F).eyeHeight(0.13F)
            .clientTrackingRange(4).updateInterval(20).noSummon());
    }

    static void init() { }

    /** A vanilla arrow that draws as its bow's 3D arrow. */
    public static final class LookArrow extends Arrow {
        public LookArrow(EntityType<? extends LookArrow> type, Level level) {
            super(type, level);
        }
    }

    /** {@code arrow} as the bow's own look when it is a plain arrow; otherwise {@code arrow}. */
    static AbstractArrow look(AbstractArrow arrow, DeferredHolder<EntityType<?>, EntityType<LookArrow>> type) {
        if (arrow.getClass() != Arrow.class || !(arrow.level() instanceof ServerLevel level)) {
            return arrow;
        }
        LookArrow look = new LookArrow(type.get(), level);
        look.restoreFrom(arrow);
        look.setOwner(arrow.getOwner());
        return look;
    }

    private ArrowLooks() { }
}
