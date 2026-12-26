package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Copper Scythe, the craftable one. Like copper blocks it oxidizes, a stage at a time, by chance on each hit (exposed,
 * weathered, oxidized), and each stage widens its sweeps. Clicking honeycomb onto it in an inventory waxes it, which
 * stops the oxidizing where it is. The stage and wax live in the stack's custom data; the stage is also custom model
 * data, so the item model can pick a look per stage. Numbers in {@code ostentum/weapon_tricks/copper_scythe.json}.
 */
public final class CopperScythe {
    static final Tier MATERIAL = new SimpleTier(BlockTags.INCORRECT_FOR_STONE_TOOL, 300, 5.0F, 2.0F, 13, () -> Ingredient.of(Items.COPPER_INGOT));

    public static final DeferredItem<Item> SCYTHE = Weapons.item("copper_scythe", Scythe::new, p -> p.sword(MATERIAL, 3.0F, -2.9F));

    public static final int MAX_STAGE = 3;

    static void init() {
        FEnchantments.listen("on_sweep", CopperScythe::sweep);
        FEnchantments.listen("on_scythe_hit", CopperScythe::hit);
    }

    public static int stage(ItemStack stack) {
        return Math.max(0, Math.min(MAX_STAGE, Weapons.data(stack).getInt("oxidation")));
    }

    public static boolean waxed(ItemStack stack) {
        return Weapons.data(stack).getBoolean("waxed");
    }

    private static void sweep(WeaponHook hook) {
        if (hook.stack.is(SCYTHE.get())) {
            hook.radius *= 1 + stage(hook.stack) * WeaponTricks.get(SCYTHE, "radius_per_stage", 0.15);
        }
    }

    private static void hit(WeaponHook hook) {
        ItemStack stack = hook.stack;
        if (!stack.is(SCYTHE.get()) || waxed(stack) || stage(stack) >= MAX_STAGE
            || hook.level.getRandom().nextDouble() >= WeaponTricks.get(SCYTHE, "oxidize_chance", 0.02)) {
            return;
        }
        int next = stage(stack) + 1;
        Weapons.edit(stack, tag -> tag.putInt("oxidation", next));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(next));
        hook.level.playSound(null, hook.user.getX(), hook.user.getY(), hook.user.getZ(), SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.PLAYERS, 0.6F, 0.8F);
    }

    static final class Scythe extends Item {
        Scythe(Properties properties) {
            super(properties);
        }

        /** Honeycomb clicked onto the scythe waxes it. */
        @Override
        public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
            if (!other.is(Items.HONEYCOMB) || waxed(stack) || !slot.allowModification(player)) {
                return false;
            }
            Weapons.edit(stack, tag -> tag.putBoolean("waxed", true));
            stack.set(DataComponents.ITEM_NAME, Component.translatable("item.ostentum.waxed_copper_scythe"));
            other.shrink(1);
            player.playSound(SoundEvents.HONEYCOMB_WAX_ON, 1.0F, 1.0F);
            return true;
        }
    }

    private CopperScythe() {}
}
