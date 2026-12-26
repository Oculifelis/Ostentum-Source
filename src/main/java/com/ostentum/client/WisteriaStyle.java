package com.ostentum.client;

import com.fundamentum.whip.WhipStyle;
import com.fundamentum.whip.WhipsClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ostentum.Ostentum;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The Wisteria Whip's three cords (1.9.10), one in each of the wisteria's blossom colours: lavender, salmon and sky blue.
 * Fundamentum draws every strand of a whip in the one lash texture, so this style takes over the ribbon and draws each
 * strand in its own, all from Regions Unexplored's own wisteria: the lash is RU's shrub tangle of leaves, blossom clumps
 * and twig, and along it, at uneven places fixed per strand, sit tufts of blossom and of leaves (turned and mirrored at
 * random, a little to either side) and racemes hanging at a slant that sway, more mid-swing. Lit like Fundamentum's cord
 * (the packed light at each point). Client only; registered from {@link OstentumClient} when Regions Unexplored is
 * loaded.
 */
final class WisteriaStyle implements WhipStyle {
    private static final Identifier[] CORDS = {
        Ostentum.id("textures/entity/whip/wisteria_whip.png"),
        Ostentum.id("textures/entity/whip/wisteria_whip_salmon.png"),
        Ostentum.id("textures/entity/whip/wisteria_whip_sky.png")};

    static void register() {
        WhipsClient.style(Ostentum.id("wisteria_whip"), new WisteriaStyle());
    }

    @Override
    public boolean ribbon() {
        return false;
    }

    @Override
    public void draw(Cord cord, PoseStack pose, SubmitNodeCollector collector) {
        Identifier texture = CORDS[Math.floorMod(cord.strand(), CORDS.length)];
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (at, buffer) -> ribbon(at, buffer, cord));
    }

    /** How long a raceme hangs at the handle end (blocks); they shorten toward the tip. */
    private static final double RACEME = 0.24;
    /** Half a raceme's width (blocks). */
    private static final double RACEME_HALF = 0.065;
    /** Half a tuft's width at the handle end and at the tip (blocks). */
    private static final double TUFT = 0.11, TUFT_TIP = 0.075;
    /** The lash tangle's body rows (v 0 to 22/32) and how many points one pass of them spans. */
    private static final float BODY = 22 / 32.0F;
    private static final int REPEAT = 5;

    /**
     * Fundamentum's camera-facing strip (u 0 to 0.25 across, tapering by the whip's widths, the tangle repeating), then
     * along it, at places picked by a hash of the point and the strand (so they stay put from frame to frame):
     * racemes (u 0.25 to 0.5) hung at a slant that sways, and tufts of blossom or of leaves (u 0.5 to 1) facing the
     * camera, turned and mirrored, a little off to either side.
     */
    private static void ribbon(PoseStack.Pose at, VertexConsumer buffer, Cord cord) {
        Vec3[] p = cord.points();
        int n = p.length;
        if (n < 2) {
            return;
        }
        Vec3[] left = new Vec3[n], right = new Vec3[n], sides = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 tangent = p[Math.min(n - 1, i + 1)].subtract(p[Math.max(0, i - 1)]);
            Vec3 side = tangent.cross(p[i].scale(-1));
            side = side.lengthSqr() < 1.0E-10 ? new Vec3(0, 1, 0) : side.normalize();
            double half = Mth.lerp(cord.along(i), cord.whip().width, cord.whip().tipWidth) * 0.5;
            sides[i] = side;
            left[i] = p[i].add(side.scale(half));
            right[i] = p[i].subtract(side.scale(half));
        }
        int[] light = cord.light();
        for (int i = 0; i < n - 1; i++) {
            // the tangle repeats every few points (rows 0 to 22) so it is not smeared down the whole lash; the last
            // two segments take the thinning tip rows
            float v0, v1;
            if (i >= n - 3) {
                v0 = BODY + (1 - BODY) * (i - (n - 3)) / 2.0F;
                v1 = BODY + (1 - BODY) * (i + 1 - (n - 3)) / 2.0F;
            } else {
                v0 = BODY * (i % REPEAT) / REPEAT;
                v1 = BODY * (i % REPEAT + 1) / REPEAT;
            }
            int l0 = light[Math.min(i, light.length - 1)], l1 = light[Math.min(i + 1, light.length - 1)];
            quad(at, buffer, left[i], 0, v0, l0, right[i], 0.25F, v0, l0, right[i + 1], 0.25F, v1, l1, left[i + 1], 0, v1, l1);
        }
        double time = System.nanoTime() * 2.0E-8;
        double sway = cord.swinging() ? 0.45 : 0.14;
        for (int i = 1; i < n; i++) {
            int h = hash(i * 31 + cord.strand() * 977);
            double along = cord.along(i);
            int l = light[Math.min(i, light.length - 1)];
            if ((h & 3) != 0) {
                // a raceme, hung at a slant of up to about 25 degrees either side, swaying
                double tilt = (((h >> 2) & 63) / 63.0 - 0.5) * 0.9 + Math.sin(time + i * 1.7 + cord.strand()) * sway;
                Vec3 across = horizontal(p[i]);
                Vec3 down = new Vec3(0, -Math.cos(tilt), 0).add(across.scale(Math.sin(tilt)));
                Vec3 width = down.cross(p[i]);
                if (width.lengthSqr() > 1.0E-10) {
                    width = width.normalize().scale(RACEME_HALF * Mth.lerp(along, 1.0, 0.7));
                    double length = RACEME * Mth.lerp(along, 1.0, 0.55) * (0.75 + 0.5 * ((h >> 8) & 15) / 15.0);
                    Vec3 top = p[i].add(sides[i].scale((((h >> 12) & 15) / 15.0 - 0.5) * cord.whip().width));
                    Vec3 bottom = top.add(down.scale(length));
                    float va = ((h >> 16) & 1) == 0 ? 0 : 0.5F, vb = va + 0.5F;
                    quad(at, buffer, top.add(width), 0.25F, va, l, top.subtract(width), 0.5F, va, l, bottom.subtract(width), 0.5F, vb, l,
                        bottom.add(width), 0.25F, vb, l);
                }
            }
            if (((h >> 17) & 7) < 7) {
                // a tuft: blossom or leaves, half and half, turned any way and maybe mirrored
                double size = Mth.lerp(along, TUFT, TUFT_TIP) * (0.75 + 0.5 * ((h >> 20) & 15) / 15.0);
                double turn = ((h >> 24) & 63) / 63.0 * Mth.TWO_PI;
                Vec3 view = p[i].normalize();
                Vec3 e1 = horizontal(p[i]);
                Vec3 e2 = e1.cross(view).normalize();
                Vec3 a = e1.scale(Math.cos(turn) * size).add(e2.scale(Math.sin(turn) * size));
                Vec3 b = e2.scale(Math.cos(turn) * size).subtract(e1.scale(Math.sin(turn) * size));
                Vec3 c = p[i].add(sides[i].scale((((h >> 4) & 15) / 15.0 - 0.5) * size * 1.2)).add(0, -size * 0.25, 0);
                float va = ((h >> 30) & 1) == 0 ? 0 : 0.5F, vb = va + 0.5F;
                float ua = ((h >> 29) & 1) == 0 ? 0.5F : 1, ub = 1.5F - ua;
                quad(at, buffer, c.subtract(a).add(b), ua, va, l, c.add(a).add(b), ub, va, l, c.add(a).subtract(b), ub, vb, l,
                    c.subtract(a).subtract(b), ua, vb, l);
            }
        }
    }

    /** A horizontal unit vector across the line of sight to a point (the camera is at the origin). */
    private static Vec3 horizontal(Vec3 point) {
        Vec3 across = new Vec3(point.z, 0, -point.x);
        return across.lengthSqr() < 1.0E-10 ? new Vec3(1, 0, 0) : across.normalize();
    }

    private static int hash(int x) {
        x ^= x >>> 16;
        x *= 0x7FEB352D;
        x ^= x >>> 15;
        x *= 0x846CA68B;
        return x ^ (x >>> 16);
    }

    /**
     * One quad, wound to face the camera (at the origin). Drawn once only: the entity shaders light a face seen from
     * behind as if its normal pointed the other way, so a back face (normal up, seen from behind) came out dark.
     */
    private static void quad(PoseStack.Pose at, VertexConsumer buffer, Vec3 a, float ua, float va, int la, Vec3 b, float ub,
                             float vb, int lb, Vec3 c, float uc, float vc, int lc, Vec3 d, float ud, float vd, int ld) {
        if (b.subtract(a).cross(c.subtract(a)).dot(a) > 0) {
            vertex(at, buffer, d, ud, vd, ld);
            vertex(at, buffer, c, uc, vc, lc);
            vertex(at, buffer, b, ub, vb, lb);
            vertex(at, buffer, a, ua, va, la);
        } else {
            vertex(at, buffer, a, ua, va, la);
            vertex(at, buffer, b, ub, vb, lb);
            vertex(at, buffer, c, uc, vc, lc);
            vertex(at, buffer, d, ud, vd, ld);
        }
    }

    private static void vertex(PoseStack.Pose at, VertexConsumer buffer, Vec3 p, float u, float v, int light) {
        buffer.addVertex(at, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, 1, 0);
    }
}
