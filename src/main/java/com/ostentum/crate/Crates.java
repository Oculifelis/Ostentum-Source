package com.ostentum.crate;

import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ostentum.Ostentum;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/**
 * Crate piles: crates of one tier that touch on any side share one storage. Each tier's crate size and pile limit come
 * from {@code data/<namespace>/ostentum/crate_piles/<tier>.json}; the pile contents live in {@link CratePiles}.
 */
public final class Crates {
    /** A crate tier. {@code mod} is the mod its metal comes from, or null for the vanilla tiers. */
    public record Tier(String name, String texture, String mod, boolean metal, MapColor color, SoundType sound) {
    }

    /**
     * What a crate block reads from data: the pile key (crates join only with the same key), slots each, crates at most,
     * whether the pile keeps its stacks in random slots ("random_slots", on unless a pack turns it off), whether opening
     * the pile reshuffles it ("reshuffle", on unless a pack turns it off), and how many ticks a pile keeps its last order
     * before an open may reshuffle it again ("reshuffle_cooldown", 0 for every open).
     */
    public record Settings(String key, int slotsPerCrate, int maxCrates, boolean randomSlots, boolean reshuffle,
                           int reshuffleCooldown) {
    }

    public static final int DEFAULT_SLOTS = 18;
    public static final int DEFAULT_MAX = 125;

    public static final List<Tier> TIERS = List.of(
        new Tier("crate", "wood", null, false, MapColor.WOOD, SoundType.WOOD),
        new Tier("copper_crate", "copper", null, true, MapColor.COLOR_ORANGE, SoundType.COPPER),
        new Tier("iron_crate", "iron", null, true, MapColor.METAL, SoundType.METAL),
        new Tier("bronze_crate", "bronze", "metallurgy", true, MapColor.TERRACOTTA_ORANGE, SoundType.METAL),
        new Tier("steel_crate", "steel", "metallurgy", true, MapColor.COLOR_GRAY, SoundType.METAL),
        new Tier("mithril_crate", "mithril", "metallurgy", true, MapColor.COLOR_LIGHT_BLUE, SoundType.METAL),
        new Tier("adamantine_crate", "adamantine", "metallurgy", true, MapColor.COLOR_RED, SoundType.METAL),
        new Tier("thaumium_crate", "thaumium", "thaumaturge", true, MapColor.COLOR_PURPLE, SoundType.METAL),
        new Tier("void_metal_crate", "void_metal", "thaumaturge", true, MapColor.COLOR_BLACK, SoundType.METAL));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Ostentum.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Ostentum.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Ostentum.MODID);

    public static final Map<String, DeferredBlock<CrateBlock>> BLOCKS_BY_TIER = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> ITEMS_BY_TIER = new LinkedHashMap<>();

    static {
        for (Tier tier : TIERS) {
            BlockBehaviour.Properties p = BlockBehaviour.Properties.of().mapColor(tier.color()).sound(tier.sound()).pushReaction(PushReaction.BLOCK);
            if (tier.metal()) {
                p.strength(5.0F, 6.0F).requiresCorrectToolForDrops();
            } else {
                p.strength(2.5F).ignitedByLava();
            }
            DeferredBlock<CrateBlock> block = BLOCKS.registerBlock(tier.name(), CrateBlock::new, p);
            BLOCKS_BY_TIER.put(tier.name(), block);
            ITEMS_BY_TIER.put(tier.name(), Ostentum.ITEMS.registerSimpleBlockItem(tier.name(), block));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrateBlockEntity>> CRATE_BE = BLOCK_ENTITIES.register("crate",
        () -> BlockEntityType.Builder.of(CrateBlockEntity::new, BLOCKS_BY_TIER.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<CrateMenu>> MENU = MENUS.register("crate",
        () -> new MenuType<>(CrateMenu::new, FeatureFlags.VANILLA_SET));

    /** One entry per pile kind, keyed by file id: {"blocks": [ids or #tags], "slots_per_crate": n, "max_crates": n, "random_slots": bool,
     * "reshuffle": bool, "reshuffle_cooldown": ticks}. */
    public static final DataTable<JsonObject> PILE_DATA = DataTables.registerJson(Ostentum.id("crate_piles"), "ostentum/crate_piles");

    private Crates() {
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(Crates::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CRATE_BE.get(), (be, side) -> new InvWrapper(be));
    }

    /** False for a mod-metal tier whose mod is not loaded, so the creative tab leaves it out. */
    public static boolean visible(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (!Ostentum.MODID.equals(id.getNamespace())) {
            return true;
        }
        for (Tier tier : TIERS) {
            if (tier.name().equals(id.getPath())) {
                return tier.mod() == null || ModList.get().isLoaded(tier.mod());
            }
        }
        return true;
    }

    /** The data entry that names this block, or a lone entry keyed by the block's own id with the default numbers. */
    public static Settings settings(Block block) {
        String blockId = BuiltInRegistries.BLOCK.getKey(block).toString();
        for (Map.Entry<ResourceLocation, JsonObject> e : PILE_DATA.rawEntries().entrySet()) {
            if (names(e.getValue(), block, blockId)) {
                return fromJson(e.getKey().toString(), e.getValue());
            }
        }
        return new Settings(blockId, DEFAULT_SLOTS, DEFAULT_MAX, true, true, 0);
    }

    /** The numbers for a pile key, as {@link #settings(Block)} gave them out. */
    public static Settings settings(String key) {
        ResourceLocation id = ResourceLocation.tryParse(key);
        JsonObject json = id == null ? null : PILE_DATA.raw(id);
        return json == null ? new Settings(key, DEFAULT_SLOTS, DEFAULT_MAX, true, true, 0) : fromJson(key, json);
    }

    /** The settings one data entry gives, with the defaults for missing fields. */
    public static Settings fromJson(String key, JsonObject json) {
        int slots = json.has("slots_per_crate") ? json.get("slots_per_crate").getAsInt() : DEFAULT_SLOTS;
        int max = json.has("max_crates") ? json.get("max_crates").getAsInt() : DEFAULT_MAX;
        boolean random = !json.has("random_slots") || json.get("random_slots").getAsBoolean();
        boolean reshuffle = !json.has("reshuffle") || json.get("reshuffle").getAsBoolean();
        int cooldown = json.has("reshuffle_cooldown") ? json.get("reshuffle_cooldown").getAsInt() : 0;
        return new Settings(key, Math.max(1, slots), Math.max(1, max), random, reshuffle, Math.max(0, cooldown));
    }

    private static boolean names(JsonObject json, Block block, String blockId) {
        JsonElement blocks = json.get("blocks");
        if (blocks == null) {
            return false;
        }
        List<String> refs = new ArrayList<>();
        if (blocks.isJsonArray()) {
            for (JsonElement el : (JsonArray) blocks) {
                refs.add(el.getAsString());
            }
        } else {
            refs.add(blocks.getAsString());
        }
        for (String ref : refs) {
            if (ref.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(ref.substring(1));
                if (tag != null && block.defaultBlockState().is(TagKey.create(Registries.BLOCK, tag))) {
                    return true;
                }
            } else if (ref.equals(blockId)) {
                return true;
            }
        }
        return false;
    }
}
