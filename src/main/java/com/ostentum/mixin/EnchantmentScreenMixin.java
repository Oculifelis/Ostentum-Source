package com.ostentum.mixin;

import com.ostentum.client.ClientMoon;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.world.entity.player.Player;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

/** Under the Enchanted Moon the table's buttons draw as affordable whatever the player's level. */
@Mixin(EnchantmentScreen.class)
abstract class EnchantmentScreenMixin {
    @WrapOperation(method = {"extractBackground", "extractRenderState"}, require = 2,
        at = @At(value = "FIELD", target = "Lnet/minecraft/client/player/LocalPlayer;experienceLevel:I", opcode = Opcodes.GETFIELD))
    private int ostentum$levels(net.minecraft.client.player.LocalPlayer player, Operation<Integer> original) {
        return ClientMoon.enchanted() ? Integer.MAX_VALUE : original.call(player);
    }
}
