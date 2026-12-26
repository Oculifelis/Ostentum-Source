package com.ostentum.client;

import com.ostentum.Ostentum;
import com.ostentum.entity.Amberback;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** The Amberback pet: its model, skin and the glowing shards, which run from amber to experience green as it banks experience. */
public class AmberbackRenderer extends MobRenderer<Amberback, AmberbackModel> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Ostentum.id("amberback"), "main");
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[Amberback.XP_STAGES];
    private static final RenderType[] GLOWS = new RenderType[Amberback.XP_STAGES];

    static {
        for (int i = 0; i < Amberback.XP_STAGES; i++) {
            String name = i == 0 ? "amberback" : "amberback_xp" + i;
            TEXTURES[i] = Ostentum.id("textures/entity/" + name + ".png");
            GLOWS[i] = RenderType.eyes(Ostentum.id("textures/entity/" + name + "_glow.png"));
        }
    }

    /** The stage of the pet being drawn now, set with its skin and read by the glow layer straight after. */
    private int stage;

    public AmberbackRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AmberbackModel(ctx.bakeLayer(LAYER)), 0.35F);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOWS[stage];
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(Amberback pet) {
        stage = pet.xpStage();
        return TEXTURES[stage];
    }
}
