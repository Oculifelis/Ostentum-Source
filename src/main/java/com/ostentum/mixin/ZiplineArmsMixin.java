package com.ostentum.mixin;

import com.ostentum.weapon.Zipline;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A zipline rider hangs from the rope by both hands, legs loose. */
@Mixin(PlayerModel.class)
abstract class ZiplineArmsMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void ostentum$hang(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
                               CallbackInfo ci) {
        if (!(entity.getVehicle() instanceof Zipline.Rider)) {
            return;
        }
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        model.rightArm.xRot = (float) Math.PI;
        model.rightArm.yRot = 0.0F;
        model.rightArm.zRot = 0.12F;
        model.leftArm.xRot = (float) Math.PI;
        model.leftArm.yRot = 0.0F;
        model.leftArm.zRot = -0.12F;
        float sway = ageInTicks * 0.1F;
        model.rightLeg.yRot = 0;
        model.leftLeg.yRot = 0;
        model.rightLeg.xRot = 0.12F + (float) Math.sin(sway) * 0.06F;
        model.leftLeg.xRot = -0.05F - (float) Math.sin(sway) * 0.06F;
        model.rightLeg.zRot = 0.03F;
        model.leftLeg.zRot = -0.03F;
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
}
