package com.ostentum.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ostentum.ElytraLooks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Elytra looks on worn wings (1.21.1): an elytra with {@code ostentum:elytra_look} draws its look's texture, over a cape or
 * skin elytra too, since the player chose the look. Reads the chest slot as the layer does, so Fundamentum's cosmetic
 * chest slot (swapped in for the render) shows its look as well.
 */
@Mixin(ElytraLayer.class)
public abstract class ElytraLayerMixin {
    @Unique
    private static ResourceLocation ostentum$look;

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V", at = @At("HEAD"))
    private void ostentum$readLook(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float a, float b, float c, float d, float e, float f, CallbackInfo ci) {
        ostentum$look = ElytraLooks.wornTexture(entity.getItemBySlot(EquipmentSlot.CHEST));
    }

    @ModifyArg(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderType;armorCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"))
    private ResourceLocation ostentum$lookTexture(ResourceLocation texture) {
        ResourceLocation look = ostentum$look;
        ostentum$look = null;
        return look != null ? look : texture;
    }
}
