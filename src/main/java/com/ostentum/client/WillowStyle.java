package com.ostentum.client;

import com.fundamentum.whip.WhipStyle;
import com.fundamentum.whip.WhipsClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ostentum.Ostentum;
import com.ostentum.weapon.OstentumFx;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Willow Whip's leaves (1.9.10): now and then a long thin willow leaf (Ostentum's own willow_leaf particle) drifts
 * off the cord and sways slowly down, point first, a little more often mid-swing,
 * and a few shake loose at the crack. Kept sparse on purpose (at most one leaf a tick for each player, about 4 a
 * swing, and one every few seconds from the coil at rest). Client only; registered from {@link OstentumClient} when
 * Biomes O' Plenty is loaded.
 */
final class WillowStyle implements WhipStyle {
    /** The leaf sprites carry the cord's own greens, so they are sent untinted (white). */
    private static final int WHITE = 0xFFFFFFFF;
    /** The chance a tick of a leaf leaving the cord, mid-swing and at rest. */
    private static final float SWINGING = 0.45F, RESTING = 0.02F;
    /** Leaves shaken loose at the crack. */
    private static final int CRACK = 3;
    private static final Map<Player, Long> LAST = new WeakHashMap<>();

    static void register() {
        WhipsClient.style(Ostentum.id("willow_whip"), new WillowStyle());
    }

    @Override
    public void draw(Cord cord, PoseStack pose, SubmitNodeCollector collector) {
        Player player = cord.player();
        Level level = player.level();
        long now = level.getGameTime();
        Vec3[] p = cord.points();
        if (cord.strand() != 0 || p.length < 2 || Long.valueOf(now).equals(LAST.get(player))) {
            return;
        }
        LAST.put(player, now);
        RandomSource random = level.getRandom();
        if (random.nextFloat() < (cord.swinging() ? SWINGING : RESTING)) {
            leaf(level, cord.world(1 + random.nextInt(p.length - 1)), random);
        }
    }

    @Override
    public void crack(ClientLevel level, Player player, Vec3 tip, RandomSource random) {
        for (int i = 0; i < CRACK; i++) {
            leaf(level, tip.add((random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.5), random);
        }
    }

    private static void leaf(Level level, Vec3 at, RandomSource random) {
        level.addParticle(ColorParticleOption.create(OstentumFx.WILLOW.get(), WHITE), at.x, at.y, at.z,
            (random.nextDouble() - 0.5) * 0.02, -0.01, (random.nextDouble() - 0.5) * 0.02);
    }
}
