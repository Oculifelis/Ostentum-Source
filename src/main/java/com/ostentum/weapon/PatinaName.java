package com.ostentum.weapon;

import net.minecraft.world.item.ItemStack;

/**
 * Copper Gauntlets named "Patina in anvil" show the weathered verdigris hand model (copper_gauntlets_worn_patina)
 * instead of the bright worked copper. Client model only: the item property ostentum:patina, registered in
 * WeaponsClient, reads {@link #matches}.
 */
public final class PatinaName {
    public static final String NAME = "Patina in anvil";

    private PatinaName() {}

    public static boolean matches(ItemStack stack) {
        return stack.hasCustomHoverName() && stack.getHoverName().getString().trim().equalsIgnoreCase(NAME);
    }
}
