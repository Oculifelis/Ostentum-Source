package com.ostentum.client;

import com.ostentum.Ostentum;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Elytra looks are smithing recipes that swap a glider's equipment asset (data/ostentum/recipe/*_elytra_smithing.json).
 * Any glider whose asset has a lang key {@code item.<namespace>.elytra_look.<path>} gets that line under its name, so a
 * pack that adds a look only adds the recipe, the equipment asset, the textures and the lang line.
 */
@EventBusSubscriber(modid = Ostentum.MODID, value = Dist.CLIENT)
public final class ElytraLookTooltip {
    private ElytraLookTooltip() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null || !stack.has(DataComponents.GLIDER) || equippable.assetId().isEmpty()) {
            return;
        }
        var id = equippable.assetId().get().identifier();
        String key = "item." + id.getNamespace() + ".elytra_look." + id.getPath();
        if (Language.getInstance().has(key)) {
            var lines = event.getToolTip();
            lines.add(Math.min(1, lines.size()), Component.translatable(key).withStyle(ChatFormatting.GRAY));
        }
    }
}
