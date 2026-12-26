package com.ostentum.weapon;

import com.ostentum.Ostentum;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FrostedIceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * The Frostbite Hatchet's ice: frosted ice that ages through its four cracked looks and melts back to water on its own
 * clock, in any light, as Frost Walker's ice does in daylight. Its next step is a scheduled block tick, saved with the
 * chunk, so ice left in an unloaded chunk carries on aging when the chunk loads again. Timing comes from
 * {@code ostentum/weapon_tricks/frostbite_hatchet.json}: {@code ice_hold_min}/{@code ice_hold_max} ticks before the first
 * crack, then {@code ice_step_min}/{@code ice_step_max} ticks per further step.
 */
public final class FrostbiteIce extends FrostedIceBlock {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Ostentum.MODID);
    public static final RegistryObject<FrostbiteIce> ICE = BLOCKS.register("frostbite_ice", () -> new FrostbiteIce(props()));

    public FrostbiteIce(BlockBehaviour.Properties properties) {
        super(properties);
    }

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.ICE).friction(0.98F).strength(0.5F).sound(SoundType.GLASS).noOcclusion().noLootTable()
            .isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false);
    }

    static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
    }

    /** Ticks before freshly frozen ice starts to crack. */
    static int hold(RandomSource random) {
        int min = Math.max(1, WeaponTricks.get(FrostbiteHatchet.HATCHET, "ice_hold_min", 60));
        return Mth.nextInt(random, min, Math.max(min, WeaponTricks.get(FrostbiteHatchet.HATCHET, "ice_hold_max", 120)));
    }

    private static int step(RandomSource random) {
        int min = Math.max(1, WeaponTricks.get(FrostbiteHatchet.HATCHET, "ice_step_min", 20));
        return Mth.nextInt(random, min, Math.max(min, WeaponTricks.get(FrostbiteHatchet.HATCHET, "ice_step_max", 40)));
    }

    /** One step older, and water again after the last one. */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < 3) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, step(random));
        } else {
            melt(state, level, pos);
        }
    }

    /** No random ticks: it keeps to its own clock. */
    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
    }
}
