package com.ostentum.weapon;

import com.fundamentum.enchant.FEnchantments;
import com.fundamentum.enchant.WeaponHook;
import com.ostentum.Harvest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Sniffer Scythe: its sweeps (backswing, whirl, reap pull) also harvest every fully grown crop in reach and plant it
 * again from the drops. Crops are {@code #ostentum:harvest_crops}; anything not fully grown is left alone. Moves and
 * damage are in {@code fundamentum/scythes/sniffer_scythe.json}, the harvest numbers in
 * {@code ostentum/weapon_tricks/sniffer_scythe.json}.
 */
public final class SnifferScythe {
    static final Tier MATERIAL = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 900, 6.0F, 3.0F, 15, () -> Ingredient.of(Items.IRON_INGOT));

    public static final DeferredItem<Item> SCYTHE = Weapons.item("sniffer_scythe", Item::new, p -> p.rarity(Rarity.UNCOMMON)
        .sword(MATERIAL, 3.0F, -2.9F));

    /** When each player's scythe last harvested, so a whirl harvests every few ticks and not every tick. */
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    static void init() {
        FEnchantments.listen("on_sweep", SnifferScythe::sweep);
    }

    private static void sweep(WeaponHook hook) {
        if (!hook.stack.is(SCYTHE.get())) {
            return;
        }
        long now = hook.level.getGameTime();
        Long last = LAST.get(hook.user.getUUID());
        if (last != null && now - last < WeaponTricks.get(SCYTHE, "every", 10)) {
            return;
        }
        LAST.put(hook.user.getUUID(), now);
        double r = hook.reach * hook.radius * WeaponTricks.get(SCYTHE, "reach_scale", 1.0);
        if (harvest(hook.level, hook.user.blockPosition(), r, (int) Math.round(WeaponTricks.get(SCYTHE, "height", 1.0)),
            hook.user, hook.stack) > 0) {
            hook.level.playSound(null, hook.user.getX(), hook.user.getY(), hook.user.getZ(), SoundEvents.CROP_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    /** Harvests and replants every ripe crop within {@code r} blocks (and {@code height} up or down); returns how many. */
    static int harvest(ServerLevel level, BlockPos centre, double r, int height, net.minecraft.world.entity.LivingEntity user, ItemStack tool) {
        int n = 0, ri = (int) Math.ceil(r);
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-ri, -height, -ri), centre.offset(ri, height, ri))) {
            if (pos.distToCenterSqr(centre.getX() + 0.5, pos.getY() + 0.5, centre.getZ() + 0.5) > r * r) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            IntegerProperty age = age(state);
            if (age == null || !state.is(Harvest.CROPS) || !Harvest.ripe(state)) {
                continue;
            }
            List<ItemStack> drops = Block.getDrops(state, level, pos, null, user, tool);
            Item seed = state.getBlock().asItem();
            for (ItemStack drop : drops) {
                if (drop.is(seed)) {
                    drop.shrink(1);
                    break;
                }
            }
            BlockPos at = pos.immutable();
            drops.forEach(drop -> Block.popResource(level, at, drop));
            level.setBlock(at, state.setValue(age, 0), Block.UPDATE_ALL);
            n++;
        }
        return n;
    }

    /** The crop's growth stage property; crops without one (melons, pumpkins) are not replantable and are skipped. */
    private static IntegerProperty age(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && property.getName().equals("age")) {
                return age;
            }
        }
        return null;
    }

    private SnifferScythe() {}
}
