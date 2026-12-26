package com.ostentum.client;

import com.ostentum.entity.Amberback;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Amberback: a hatchling sauropod with amber shards along its back. Written by tools/amberback_gen.py (rig, box UV);
 * the motion comes from {@link AmberMotion}.
 */
@SuppressWarnings("unused")
public class AmberbackModel extends HierarchicalModel<Amberback> {
    private final ModelPart root;
    private final ModelPart[] bones;

    public AmberbackModel(ModelPart root) {
        this.root = root;
        this.bones = AmberMotion.bones(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3F, -3F, -5F, 6, 5, 9),
            PartPose.offsetAndRotation(0F, 16F, 0F, 0F, 0F, 0F));
        PartDefinition p_hips = p_body.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(31, 0).addBox(-3F, -3F, 0F, 6, 5, 4),
            PartPose.offsetAndRotation(0F, 0F, 4F, 0F, 0F, 0F));
        PartDefinition p_tail1 = p_hips.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(0, 15).addBox(-1.5F, -1.5F, -1F, 3, 3, 6),
            PartPose.offsetAndRotation(0F, -1F, 4F, -0.12F, 0F, 0F));
        PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(0, 25).addBox(-1F, -1F, -1F, 2, 2, 6),
            PartPose.offsetAndRotation(0F, 0F, 5F, 0.08F, 0F, 0F));
        PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
                .texOffs(31, 34).addBox(-0.5F, -0.5F, -1F, 1, 1, 5),
            PartPose.offsetAndRotation(0F, 0F, 5F, 0.06F, 0F, 0F));
        PartDefinition p_neck1 = p_body.addOrReplaceChild("neck1", CubeListBuilder.create()
                .texOffs(19, 15).addBox(-1.5F, -1.5F, -5F, 3, 3, 6),
            PartPose.offsetAndRotation(0F, -1F, -4F, -0.8F, 0F, 0F));
        PartDefinition p_neck2 = p_neck1.addOrReplaceChild("neck2", CubeListBuilder.create()
                .texOffs(17, 25).addBox(-1.5F, -1.5F, -4F, 3, 3, 5, new CubeDeformation(-0.02F)),
            PartPose.offsetAndRotation(0F, 0F, -5F, -0.15F, 0F, 0F));
        PartDefinition p_head = p_neck2.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(38, 15).addBox(-2F, -2.5F, -4F, 4, 3, 5)
                .texOffs(39, 49).addBox(-1.5F, -1.5F, -6F, 3, 2, 2)
                .texOffs(55, 49).addBox(-0.5F, -3.5F, -3F, 1, 1, 2),
            PartPose.offsetAndRotation(0F, 0F, -3.5F, 0.95F, 0F, 0F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(36, 42).addBox(-1.5F, 0F, -4F, 3, 1, 4),
            PartPose.offsetAndRotation(0F, 0.5F, -2F, 0F, 0F, 0F));
        PartDefinition p_eyes = p_head.addOrReplaceChild("eyes", CubeListBuilder.create(),
            PartPose.offsetAndRotation(0F, -1.5F, -3F, 0F, 0F, 0F));
        PartDefinition p_saddle = p_body.addOrReplaceChild("saddle", CubeListBuilder.create(),
            PartPose.offsetAndRotation(0F, -3F, 0F, 0F, 0F, 0F));
        PartDefinition p_amber1 = p_body.addOrReplaceChild("amber1", CubeListBuilder.create()
                .texOffs(44, 34).addBox(-1F, -2.5F, -1F, 2, 4, 2),
            PartPose.offsetAndRotation(0F, -3F, -2.5F, -0.45F, 0F, 0.12F));
        PartDefinition p_amber2 = p_body.addOrReplaceChild("amber2", CubeListBuilder.create()
                .texOffs(22, 34).addBox(-1F, -3.5F, -1F, 2, 5, 2),
            PartPose.offsetAndRotation(0F, -3F, 1F, -0.5F, 0F, -0.15F));
        PartDefinition p_amber3 = p_hips.addOrReplaceChild("amber3", CubeListBuilder.create()
                .texOffs(53, 34).addBox(-1F, -2.5F, -1F, 2, 4, 2),
            PartPose.offsetAndRotation(0F, -3F, 2F, -0.55F, 0F, 0.1F));
        PartDefinition p_amber4 = p_neck1.addOrReplaceChild("amber4", CubeListBuilder.create()
                .texOffs(50, 49).addBox(-0.5F, -1.5F, -0.5F, 1, 3, 1),
            PartPose.offsetAndRotation(0F, -1.5F, -2.5F, 0.3F, 0F, -0.1F));
        PartDefinition p_leg_fl = p_body.addOrReplaceChild("leg_fl", CubeListBuilder.create()
                .texOffs(34, 25).addBox(-1F, -1F, -1.5F, 2, 4, 3),
            PartPose.offsetAndRotation(1.9F, 1F, -3F, 0F, 0F, 0F));
        PartDefinition p_leg_fl_shin = p_leg_fl.addOrReplaceChild("leg_fl_shin", CubeListBuilder.create()
                .texOffs(0, 42).addBox(-1F, -1F, -1F, 2, 4, 2, new CubeDeformation(-0.02F)),
            PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
        PartDefinition p_leg_fl_foot = p_leg_fl_shin.addOrReplaceChild("leg_fl_foot", CubeListBuilder.create()
                .texOffs(51, 42).addBox(-1.5F, 0F, -2F, 3, 1, 3),
            PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
        PartDefinition p_leg_bl = p_hips.addOrReplaceChild("leg_bl", CubeListBuilder.create()
                .texOffs(45, 25).addBox(-1F, -1F, -1.5F, 2, 4, 3),
            PartPose.offsetAndRotation(1.9F, 1F, 2F, 0F, 0F, 0F));
        PartDefinition p_leg_bl_shin = p_leg_bl.addOrReplaceChild("leg_bl_shin", CubeListBuilder.create()
                .texOffs(9, 42).addBox(-1F, -1F, -1F, 2, 4, 2, new CubeDeformation(-0.02F)),
            PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
        PartDefinition p_leg_bl_foot = p_leg_bl_shin.addOrReplaceChild("leg_bl_foot", CubeListBuilder.create()
                .texOffs(0, 49).addBox(-1.5F, 0F, -2F, 3, 1, 3),
            PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
        PartDefinition p_leg_fr = p_body.addOrReplaceChild("leg_fr", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-1F, -1F, -1.5F, 2, 4, 3),
            PartPose.offsetAndRotation(-1.9F, 1F, -3F, 0F, 0F, 0F));
        PartDefinition p_leg_fr_shin = p_leg_fr.addOrReplaceChild("leg_fr_shin", CubeListBuilder.create()
                .texOffs(18, 42).addBox(-1F, -1F, -1F, 2, 4, 2, new CubeDeformation(-0.02F)),
            PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
        PartDefinition p_leg_fr_foot = p_leg_fr_shin.addOrReplaceChild("leg_fr_foot", CubeListBuilder.create()
                .texOffs(13, 49).addBox(-1.5F, 0F, -2F, 3, 1, 3),
            PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
        PartDefinition p_leg_br = p_hips.addOrReplaceChild("leg_br", CubeListBuilder.create()
                .texOffs(11, 34).addBox(-1F, -1F, -1.5F, 2, 4, 3),
            PartPose.offsetAndRotation(-1.9F, 1F, 2F, 0F, 0F, 0F));
        PartDefinition p_leg_br_shin = p_leg_br.addOrReplaceChild("leg_br_shin", CubeListBuilder.create()
                .texOffs(27, 42).addBox(-1F, -1F, -1F, 2, 4, 2, new CubeDeformation(-0.02F)),
            PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
        PartDefinition p_leg_br_foot = p_leg_br_shin.addOrReplaceChild("leg_br_foot", CubeListBuilder.create()
                .texOffs(26, 49).addBox(-1.5F, 0F, -2F, 3, 1, 3),
            PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Amberback entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = ageInTicks - entity.tickCount;
        AmberMotion.apply(bones, ageInTicks, limbSwing, limbSwingAmount, entity.sit(partial), entity.sleep(partial), netHeadYaw, headPitch);
    }
}
