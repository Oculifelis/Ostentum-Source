package com.ostentum.client;

import net.minecraft.client.model.geom.ModelPart;

/**
 * The Amberback's clips (idle, walk, run, sit, sleep) as cosine terms, blended by how fast it moves and how far it has
 * settled into sitting or sleeping. Written by tools/amberback_gen.py from the rig; edit the generator, not this file.
 */
final class AmberMotion {
    static final String[][] PATHS = {
        {"body"},
        {"body", "hips"},
        {"body", "hips", "tail1"},
        {"body", "hips", "tail1", "tail2"},
        {"body", "hips", "tail1", "tail2", "tail3"},
        {"body", "neck1"},
        {"body", "neck1", "neck2"},
        {"body", "neck1", "neck2", "head"},
        {"body", "neck1", "neck2", "head", "jaw"},
        {"body", "neck1", "neck2", "head", "eyes"},
        {"body", "saddle"},
        {"body", "amber1"},
        {"body", "amber2"},
        {"body", "hips", "amber3"},
        {"body", "neck1", "amber4"},
        {"body", "leg_fl"},
        {"body", "leg_fl", "leg_fl_shin"},
        {"body", "leg_fl", "leg_fl_shin", "leg_fl_foot"},
        {"body", "hips", "leg_bl"},
        {"body", "hips", "leg_bl", "leg_bl_shin"},
        {"body", "hips", "leg_bl", "leg_bl_shin", "leg_bl_foot"},
        {"body", "leg_fr"},
        {"body", "leg_fr", "leg_fr_shin"},
        {"body", "leg_fr", "leg_fr_shin", "leg_fr_foot"},
        {"body", "hips", "leg_br"},
        {"body", "hips", "leg_br", "leg_br_shin"},
        {"body", "hips", "leg_br", "leg_br_shin", "leg_br_foot"}};
    /** Per clip: {bone, channel (0 rot deg, 1 pos px, 2 scale), axis, amp, cycles, phase rad, offset}. */
    private static final float[][][] CLIPS = {
        // idle
        {{0, 2, 1, 0.035F, 2F, 0F, 0F},
         {0, 2, 0, 0.021F, 2F, 0F, 0F},
         {0, 1, 1, 0.325F, 2F, 3.1416F, 0F},
         {2, 0, 1, 3.78F, 1F, 0F, 0F},
         {3, 0, 1, 4.1202F, 1F, -0.5236F, 0F},
         {4, 0, 1, 4.4604F, 1F, -1.0472F, 0F},
         {2, 0, 0, 1.89F, 2F, 1.5708F, 0F},
         {3, 0, 0, 1.89F, 2F, 1.1781F, 0F},
         {4, 0, 0, 1.89F, 2F, 0.7854F, 0F},
         {5, 0, 0, 3.78F, 2F, 1.0472F, 0F},
         {6, 0, 0, 3.78F, 2F, 0.48F, 0F},
         {7, 0, 0, 3.78F, 2F, -0.0873F, 0F},
         {7, 0, 1, 7.35F, 1F, 1.5708F, 0F},
         {8, 0, 0, 1.4F, 2F, 3.4907F, 0F},
         {5, 0, 0, 0F, 1F, 0F, -4F}},
        // walk
        {{15, 0, 0, 19.205F, 1F, 0F, 0F},
         {16, 0, 0, 10.5627F, 1F, -1.2217F, 0F},
         {17, 0, 0, 6.7217F, 1F, -2.4435F, 0F},
         {18, 0, 0, 19.205F, 1F, 3.1416F, 0F},
         {19, 0, 0, 10.5627F, 1F, 1.9199F, 0F},
         {20, 0, 0, 6.7217F, 1F, 0.6981F, 0F},
         {21, 0, 0, 19.205F, 1F, 3.1416F, 0F},
         {22, 0, 0, 10.5627F, 1F, 1.9199F, 0F},
         {23, 0, 0, 6.7217F, 1F, 0.6981F, 0F},
         {24, 0, 0, 19.205F, 1F, 0F, 0F},
         {25, 0, 0, 10.5627F, 1F, -1.2217F, 0F},
         {26, 0, 0, 6.7217F, 1F, -2.4435F, 0F},
         {0, 1, 1, 0.5F, 2F, 0F, 0F},
         {0, 0, 2, 3.36F, 1F, 0F, 0F},
         {0, 0, 1, 2.1F, 1F, 1.5708F, 0F},
         {2, 0, 1, 8.4F, 1F, 3.1416F, 0F},
         {3, 0, 1, 10.5F, 1F, 2.0944F, 0F},
         {4, 0, 1, 12.6F, 1F, 1.0472F, 0F},
         {2, 0, 0, 2.8F, 2F, 0.5236F, 0F},
         {3, 0, 0, 2.8F, 2F, 0F, 0F},
         {4, 0, 0, 2.8F, 2F, -0.5236F, 0F},
         {5, 0, 0, 4.2F, 2F, 1.309F, -4F},
         {5, 0, 1, 3.5F, 1F, 1.5708F, 0F},
         {6, 0, 0, 4.2F, 2F, 1.309F, -4F},
         {6, 0, 1, 3.5F, 1F, 1.5708F, 0F},
         {7, 0, 0, 2.8F, 2F, 3.927F, 2.4F},
         {8, 0, 0, 2.1F, 2F, 2.0944F, 0F}},
        // run
        {{15, 0, 0, 25.53F, 1F, 0F, 0F},
         {16, 0, 0, 14.0415F, 1F, -1.2217F, 0F},
         {17, 0, 0, 8.9355F, 1F, -2.4435F, 0F},
         {18, 0, 0, 25.53F, 1F, 3.1416F, 0F},
         {19, 0, 0, 14.0415F, 1F, 1.9199F, 0F},
         {20, 0, 0, 8.9355F, 1F, 0.6981F, 0F},
         {21, 0, 0, 25.53F, 1F, 0.4363F, 0F},
         {22, 0, 0, 14.0415F, 1F, -0.7854F, 0F},
         {23, 0, 0, 8.9355F, 1F, -2.0071F, 0F},
         {24, 0, 0, 25.53F, 1F, 3.5779F, 0F},
         {25, 0, 0, 14.0415F, 1F, 2.3562F, 0F},
         {26, 0, 0, 8.9355F, 1F, 1.1345F, 0F},
         {0, 1, 1, 0.494F, 2F, 0F, 0F},
         {0, 0, 2, 3.36F, 1F, 0F, 0F},
         {0, 0, 1, 2.1F, 1F, 1.5708F, 0F},
         {2, 0, 1, 6.3F, 1F, 3.1416F, 0F},
         {3, 0, 1, 7.3395F, 1F, 2.1188F, 0F},
         {4, 0, 1, 8.379F, 1F, 1.0961F, 0F},
         {2, 0, 0, 2.8F, 2F, 0.5236F, 0F},
         {3, 0, 0, 2.8F, 2F, 0F, 0F},
         {4, 0, 0, 2.8F, 2F, -0.5236F, 0F},
         {5, 0, 0, 4.2F, 2F, 1.309F, -4F},
         {5, 0, 1, 3.5F, 1F, 1.5708F, 0F},
         {6, 0, 0, 4.2F, 2F, 1.309F, -4F},
         {6, 0, 1, 3.5F, 1F, 1.5708F, 0F},
         {7, 0, 0, 2.8F, 2F, 3.927F, 2.4F},
         {8, 0, 0, 2.1F, 2F, 2.0944F, 0F}},
        // sit
        {{0, 1, 1, 0F, 1F, 0F, 1.5961F},
         {0, 0, 0, 0F, 1F, 0F, -29.3F},
         {0, 2, 1, 0.035F, 3F, 0F, 0F},
         {0, 2, 0, 0.021F, 3F, 0F, 0F},
         {15, 0, 0, 0F, 1F, 0F, 29.3F},
         {21, 0, 0, 0F, 1F, 0F, 29.3F},
         {18, 0, 0, 0F, 1F, 0F, -48.7F},
         {19, 0, 0, 0F, 1F, 0F, 165F},
         {20, 0, 0, 0F, 1F, 0F, -80F},
         {24, 0, 0, 0F, 1F, 0F, -48.7F},
         {25, 0, 0, 0F, 1F, 0F, 165F},
         {26, 0, 0, 0F, 1F, 0F, -80F},
         {2, 0, 0, 0F, 1F, 0F, 24.905F},
         {2, 0, 1, 0F, 1F, 0F, 10F},
         {3, 0, 0, 0F, 1F, 0F, 0F},
         {3, 0, 1, 0F, 1F, 0F, 6F},
         {4, 0, 0, 0F, 1F, 0F, 0F},
         {4, 0, 1, 0F, 1F, 0F, 6F},
         {5, 0, 0, 3.78F, 3F, 1.0472F, 13.185F},
         {6, 0, 0, 3.78F, 3F, 0.48F, 0F},
         {7, 0, 0, 0F, 1F, 0F, 12.65F},
         {7, 0, 1, 9.8F, 1F, 1.5708F, 0F},
         {2, 0, 1, 2.8F, 1F, 0F, 0F},
         {3, 0, 1, 4.2F, 1F, -0.5236F, 0F},
         {4, 0, 1, 5.6F, 1F, -1.0472F, 0F},
         {8, 0, 0, 0.84F, 3F, 3.4907F, 0F}},
        // sleep
        {{0, 1, 1, 0F, 1F, 0F, 5.5F},
         {0, 0, 0, 0F, 1F, 0F, 0F},
         {0, 2, 1, 0.049F, 2F, 0F, 0F},
         {0, 2, 0, 0.0294F, 2F, 0F, 0F},
         {15, 0, 0, 0F, 1F, 0F, -80F},
         {16, 0, 0, 0F, 1F, 0F, 10F},
         {17, 0, 0, 0F, 1F, 0F, 70F},
         {21, 0, 0, 0F, 1F, 0F, -80F},
         {22, 0, 0, 0F, 1F, 0F, 10F},
         {23, 0, 0, 0F, 1F, 0F, 70F},
         {18, 0, 0, 0F, 1F, 0F, -78F},
         {19, 0, 0, 0F, 1F, 0F, 165F},
         {20, 0, 0, 0F, 1F, 0F, -80F},
         {24, 0, 0, 0F, 1F, 0F, -78F},
         {25, 0, 0, 0F, 1F, 0F, 165F},
         {26, 0, 0, 0F, 1F, 0F, -80F},
         {2, 0, 1, 0F, 1F, 0F, 28F},
         {2, 0, 0, 0F, 1F, 0F, 0F},
         {3, 0, 1, 0F, 1F, 0F, 28F},
         {3, 0, 0, 0F, 1F, 0F, 0F},
         {4, 0, 1, 0F, 1F, 0F, 28F},
         {4, 0, 0, 0F, 1F, 0F, 0F},
         {3, 0, 1, 2.1F, 1F, 0F, 0F},
         {4, 0, 1, 3.15F, 1F, -0.6981F, 0F},
         {5, 0, 1, 0F, 1F, 0F, -32F},
         {5, 0, 0, 0F, 1F, 0F, 18F},
         {6, 0, 1, 0F, 1F, 0F, -32F},
         {6, 0, 0, 0F, 1F, 0F, 6F},
         {7, 0, 0, 1.68F, 2F, 3.4907F, 8F},
         {7, 0, 1, 0F, 1F, 0F, -18F},
         {8, 0, 0, 0.84F, 2F, 3.4907F, 0F}}};
    private static final float[] LENGTH = {6F, 1.6F, 0.768F, 7.5F, 6F};
    private static final float WALK_BPS = 1F, RUN_BPS = 3.75F;
    private static final int IDLE = 0, WALK = 1, RUN = 2, SIT = 3, SLEEP = 4;
    private static final float DEG = (float) Math.PI / 180F;
    private static final int HEAD = index("head"), NECK2 = index("neck2");

    private AmberMotion() {}

    static ModelPart[] bones(ModelPart root) {
        ModelPart[] out = new ModelPart[27];
        for (int i = 0; i < PATHS.length; i++) {
            ModelPart p = root;
            for (String name : PATHS[i]) {
                p = p.getChild(name);
            }
            out[i] = p;
        }
        return out;
    }

    /**
     * Adds the blended pose onto parts already at rest. walkPos and walkSpeed are the vanilla walk animation values
     * (walkPos grows about 4 per block moved), sit and sleep run 0..1.
     */
    static void apply(ModelPart[] bones, float ageTicks, float walkPos, float walkSpeed, float sit, float sleep, float headYaw, float headPitch) {
        float rest = Math.max(sit, sleep);
        float moving = clamp(walkSpeed * 3F);
        float run = clamp((walkSpeed * 5F - 2.2F) / 1.5F);
        float seconds = ageTicks / 20F;
        float blocks = walkPos / 4F;
        play(bones, IDLE, seconds, (1F - moving) * (1F - rest));
        play(bones, WALK, blocks / WALK_BPS, moving * (1F - run) * (1F - rest));
        play(bones, RUN, blocks / RUN_BPS, moving * run * (1F - rest));
        play(bones, SIT, seconds, sit * (1F - sleep));
        play(bones, SLEEP, seconds, sleep);
        float look = 1F - sleep;
        bones[HEAD].yRot += headYaw * DEG * 0.55F * look;
        bones[NECK2].yRot += headYaw * DEG * 0.3F * look;
        bones[HEAD].xRot += headPitch * DEG * 0.5F * look;
    }

    private static void play(ModelPart[] bones, int clip, float t, float weight) {
        if (weight <= 0.001F) {
            return;
        }
        float length = LENGTH[clip];
        float local = t % length;
        if (local < 0F) {
            local += length;
        }
        for (float[] term : CLIPS[clip]) {
            float v = weight * (term[6] + term[3] * (float) Math.cos(2.0 * Math.PI * term[4] * local / length + term[5]));
            ModelPart p = bones[(int) term[0]];
            int axis = (int) term[2];
            switch ((int) term[1]) {
                case 0 -> {
                    float r = v * DEG;
                    if (axis == 0) p.xRot += r; else if (axis == 1) p.yRot += r; else p.zRot += r;
                }
                case 1 -> {
                    if (axis == 0) p.x += v; else if (axis == 1) p.y += v; else p.z += v;
                }
                default -> {
                    if (axis == 0) p.xScale *= 1F + v; else if (axis == 1) p.yScale *= 1F + v; else p.zScale *= 1F + v;
                }
            }
        }
    }

    private static int index(String bone) {
        for (int i = 0; i < PATHS.length; i++) {
            if (PATHS[i][PATHS[i].length - 1].equals(bone)) {
                return i;
            }
        }
        throw new IllegalArgumentException(bone);
    }

    private static float clamp(float v) {
        return v < 0F ? 0F : Math.min(v, 1F);
    }
}
