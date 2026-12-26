package com.ostentum.weapon;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;

/**
 * The Voidstring Bow's shot (1.9.10), in an ender pearl's colours and vanilla's own particles: a pearl-teal core
 * fading to the pearl's dark green, two dark strands winding round it, purple portal sparks shed behind; where it
 * lands, the portal's purple is drawn in, a ring of pearl dust hangs and reverse-portal sparks rise.
 */
final class VoidFx {
    /** The pearl's bright teal, its dark green and the void's purple-black. */
    static final int TEAL = 0x3FC7A8;
    static final int GREEN = 0x0F5A4B;
    static final int VOID = 0x220C33;

    private static final DustColorTransitionOptions CORE = dust(TEAL, GREEN, 1.0F);
    private static final DustColorTransitionOptions STRAND = dust(GREEN, VOID, 0.7F);
    private static final DustColorTransitionOptions RING = dust(TEAL, VOID, 0.9F);

    private static DustColorTransitionOptions dust(int from, int to, float size) {
        return new DustColorTransitionOptions(Vec3.fromRGB24(from).toVector3f(), Vec3.fromRGB24(to).toVector3f(), size);
    }

    /** One tick of trail, from where the arrow was at the start of the tick to where it is now. */
    static void trail(ServerLevel level, AbstractArrow arrow) {
        Vec3 from = new Vec3(arrow.xo, arrow.yo, arrow.zo);
        Vec3 to = arrow.position();
        Vec3 step = to.subtract(from);
        double length = step.length();
        if (length < 1.0E-3) {
            return;
        }
        Vec3 dir = step.scale(1 / length);
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(dir).normalize();
        int n = Math.max(2, Math.min(6, (int) Math.ceil(length * 1.5)));
        for (int i = 0; i < n; i++) {
            double f = (double) i / n;
            Vec3 p = from.add(step.scale(f));
            level.sendParticles(CORE, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            double turn = (arrow.tickCount + f) * 1.4;
            for (int s = 0; s < 2; s++) {
                double a = turn + s * Math.PI;
                Vec3 o = side.scale(Math.cos(a) * 0.16).add(up.scale(Math.sin(a) * 0.16));
                level.sendParticles(STRAND, p.x + o.x, p.y + o.y, p.z + o.z, 1, 0, 0, 0, 0);
            }
        }
        if (arrow.tickCount % 2 == 0) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, to.x, to.y, to.z, 1, 0.04, 0.04, 0.04, 0.01);
        }
        level.sendParticles(ParticleTypes.PORTAL, from.x, from.y, from.z, 1, 0.05, 0.05, 0.05, 0.25);
    }

    /** Where a shot lands: the portal's purple drawn in, a ring of pearl dust across the line of flight, sparks rising. */
    static void burst(ServerLevel level, Vec3 at, Vec3 heading) {
        level.sendParticles(ParticleTypes.PORTAL, at.x, at.y, at.z, 36, 0.15, 0.15, 0.15, 0.9);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 16, 0.12, 0.12, 0.12, 0.06);
        Vec3 dir = heading.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : heading.normalize();
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(dir).normalize();
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI * 2 / 14;
            Vec3 o = side.scale(Math.cos(a) * 0.5).add(up.scale(Math.sin(a) * 0.5));
            level.sendParticles(RING, at.x + o.x, at.y + o.y, at.z + o.z, 1, 0, 0, 0, 0);
        }
        level.sendParticles(CORE, at.x, at.y, at.z, 5, 0.08, 0.08, 0.08, 0);
    }

    private VoidFx() {}
}
