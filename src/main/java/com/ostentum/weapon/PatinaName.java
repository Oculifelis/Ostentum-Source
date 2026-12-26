package com.ostentum.weapon;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Copper Gauntlets named "Patina in anvil" show the weathered verdigris hand model (copper_gauntlets_worn_patina)
 * instead of the bright worked copper. Client model only: the condition item model property ostentum:patina_name, registered in WeaponsClient, reads {@link #matches}.
 */
public final class PatinaName {
    public static final String NAME = "Patina in anvil";

    private PatinaName() {}

    public static boolean matches(ItemStack stack) {
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        return name != null && name.getString().trim().equalsIgnoreCase(NAME);
    }
}
