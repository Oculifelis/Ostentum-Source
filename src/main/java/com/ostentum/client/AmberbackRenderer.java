package com.ostentum.client;

import com.ostentum.Ostentum;
import com.ostentum.entity.Amberback;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** The Amberback pet: its model, skin and the glowing shards, which run from amber to experience green as it banks experience. */
public class AmberbackRenderer extends MobRenderer<Amberback, AmberbackRenderer.State, AmberbackModel> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Ostentum.id("amberback"), "main");
    private static final Identifier[] TEXTURES = new Identifier[Amberback.XP_STAGES];
    private static final RenderType[] GLOWS = new RenderType[Amberback.XP_STAGES];

    static {
        for (int i = 0; i < Amberback.XP_STAGES; i++) {
            String name = i == 0 ? "amberback" : "amberback_xp" + i;
            TEXTURES[i] = Ostentum.id("textures/entity/" + name + ".png");
            GLOWS[i] = RenderTypes.eyes(Ostentum.id("textures/entity/" + name + "_glow.png"));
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
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Amberback pet, State state, float partialTicks) {
        super.extractRenderState(pet, state, partialTicks);
        state.sit = pet.sit(partialTicks);
        state.sleep = pet.sleep(partialTicks);
        state.xp = pet.xpStage();
    }

    @Override
    public Identifier getTextureLocation(State state) {
        stage = state.xp;
        return TEXTURES[stage];
    }

    /** What the model needs beyond a living entity's state: how far it has sat down and fallen asleep, and how full its bank is. */
    public static class State extends LivingEntityRenderState {
        public float sit;
        public float sleep;
        public int xp;
    }
}
