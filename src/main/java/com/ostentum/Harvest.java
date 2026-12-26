package com.ostentum;

import net.minecraftforge.common.loot.LootModifier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import com.fundamentum.moon.Moons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/** The Harvest Moon duplicates the generated loot of ripe tagged crops. */
public final class Harvest extends LootModifier {
    public static final Codec<Harvest> CODEC =
        RecordCodecBuilder.create(i -> codecStart(i).apply(i, Harvest::new));

    private Harvest(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    public static final String MOON = "ostentum:harvest";
    public static final TagKey<Block> CROPS = TagKey.create(Registries.BLOCK, Ostentum.id("harvest_crops"));

    @Override
    protected ObjectArrayList<ItemStack> doApply(
            ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state != null) loot.addAll(extra(context.getLevel(), state, loot));
        return loot;
    }

    /** The second set of drops a crop in {@code state} gets: copies of {@code drops} when ripe under the moon, else none. */
    static List<ItemStack> extra(ServerLevel level, BlockState state, List<ItemStack> drops) {
        List<ItemStack> extra = new ArrayList<>();
        if (drops.isEmpty() || !state.is(CROPS) || !ripe(state) || !Moons.isUp(level, MOON)) {
            return extra;
        }
        for (ItemStack drop : drops) {
            extra.add(drop.copy());
        }
        return extra;
    }

    /** Fully grown: every "age" property at its top value (blocks with no age, like melons, are always ripe). */
    public static boolean ripe(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && property.getName().equals("age")) {
                int max = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
                if (state.getValue(age) < max) {
                    return false;
                }
            }
        }
        return true;
    }
}
