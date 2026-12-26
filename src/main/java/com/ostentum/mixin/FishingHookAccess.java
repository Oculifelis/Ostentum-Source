package com.ostentum.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(FishingHook.class)
public interface FishingHookAccess {
    @Invoker("calculateOpenWater")
    boolean ostentum$openWater(BlockPos pos);
}
