package com.ostentum.crate;

import com.fundamentum.port.FId;
import com.fundamentum.port.FLevelData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ostentum.Ostentum;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Every crate pile in a level, saved once per level. A pile is a set of touching crates of one kind plus one list of
 * stacks; each crate adds its kind's slots. Placing a crate joins it to the piles it touches (when the result fits the
 * pile limit), breaking one spills what no longer fits, and a pile that falls apart splits in two or more.
 */
public final class CratePiles {
    private static final FLevelData<Store> DATA = FLevelData.of(FId.of(Ostentum.MODID, "crate_piles"), Store.CODEC, Store::new);

    /** A pile that no open has reshuffled yet. */
    static final long NEVER = Long.MIN_VALUE;

    private CratePiles() {
    }

    /** A player opens the pile: it reshuffles as its data allows (see {@link #opened(Pile, Crates.Settings, long)}). */
    public static boolean opened(ServerLevel level, Pile pile) {
        return opened(pile, Crates.settings(pile.key), level.getGameTime());
    }

    /**
     * Reshuffles a pile as it is opened at game time {@code now}, unless its data turns that off ("reshuffle": false)
     * or the last reshuffle was less than "reshuffle_cooldown" ticks ago; then the pile keeps its last order. True when
     * it reshuffled.
     */
    public static boolean opened(Pile pile, Crates.Settings settings, long now) {
        if (!settings.reshuffle()) {
            return false;
        }
        int cooldown = settings.reshuffleCooldown();
        if (cooldown > 0 && pile.lastShuffle != NEVER && now >= pile.lastShuffle && now - pile.lastShuffle < cooldown) {
            return false;
        }
        compact(pile);
        pile.lastShuffle = now;
        pile.setChanged();
        return true;
    }

    /** The level's piles, ready to change in place. */
    static Store store(ServerLevel level) {
        Store store = DATA.get(level);
        store.level = level;
        return store;
    }

    /** The pile a crate belongs to, joining it up first when the crate was never recorded (an old world, a lost file). */
    public static Pile pileAt(ServerLevel level, BlockPos pos) {
        Store store = store(level);
        Long id = store.index.get(pos);
        if (id == null) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CrateBlock)) {
                return null;
            }
            placed(level, pos, state.getBlock());
            id = store.index.get(pos);
        }
        return id == null ? null : store.piles.get(id);
    }

    /** A crate was put down at {@code pos}. */
    public static void placed(ServerLevel level, BlockPos pos, Block block) {
        Store store = store(level);
        Crates.Settings settings = Crates.settings(block);
        Long old = store.index.get(pos);
        if (old != null) {
            Pile was = store.piles.get(old);
            if (was != null && was.key.equals(settings.key())) {
                return;
            }
            removed(level, pos);
        }
        List<Pile> touching = new ArrayList<>();
        for (Direction dir : Direction.values()) {
            Long id = store.index.get(pos.relative(dir));
            Pile pile = id == null ? null : store.piles.get(id);
            if (pile != null && pile.key.equals(settings.key()) && !touching.contains(pile)) {
                touching.add(pile);
            }
        }
        touching.sort(Comparator.comparingInt((Pile p) -> p.positions.size()).reversed());
        int total = 1;
        for (Pile p : touching) {
            total += p.positions.size();
        }
        Pile target;
        if (!touching.isEmpty() && total <= settings.maxCrates()) {
            target = touching.get(0);
            for (Pile other : touching.subList(1, touching.size())) {
                target.positions.addAll(other.positions);
                for (ItemStack stack : other.items) {
                    if (!stack.isEmpty()) {
                        target.items.add(stack);
                    }
                }
                for (BlockPos p : other.positions) {
                    store.index.put(p, target.id);
                }
                store.piles.remove(other.id);
            }
        } else {
            target = null;
            for (Pile p : touching) {
                if (p.positions.size() < settings.maxCrates()) {
                    target = p;
                    break;
                }
            }
            if (target == null) {
                target = new Pile(store.nextId++, settings.key(), List.of(), List.of());
                target.store = store;
                store.piles.put(target.id, target);
            }
        }
        target.positions.add(pos);
        store.index.put(pos, target.id);
        compact(target);
        stamp(level, target);
        refreshLooks(level, store, target.positions);
        DATA.markDirty(level);
    }

    /** The crate at {@code pos} is gone (broken, blown up, replaced). */
    public static void removed(ServerLevel level, BlockPos pos) {
        Store store = store(level);
        Long id = store.index.remove(pos);
        Pile pile = id == null ? null : store.piles.get(id);
        if (pile == null) {
            return;
        }
        pile.positions.remove(pos);
        Set<BlockPos> touched = new HashSet<>();
        for (Direction dir : Direction.values()) {
            touched.add(pos.relative(dir));
        }
        if (pile.positions.isEmpty()) {
            for (ItemStack stack : pile.items) {
                spill(level, pos, stack);
            }
            store.piles.remove(pile.id);
            DATA.markDirty(level);
            return;
        }
        compact(pile);
        List<Set<BlockPos>> parts = parts(pile.positions);
        if (parts.size() == 1) {
            int capacity = pile.capacity();
            while (pile.items.size() > capacity) {
                spill(level, pos, pile.items.remove(pile.items.size() - 1));
            }
            pile.fit();
        } else {
            parts.sort(Comparator.comparingInt((Set<BlockPos> s) -> s.size()).reversed());
            List<ItemStack> stacks = new ArrayList<>();
            for (ItemStack stack : pile.items) {
                if (!stack.isEmpty()) {
                    stacks.add(stack);
                }
            }
            List<Pile> piles = new ArrayList<>();
            pile.positions.clear();
            pile.positions.addAll(parts.get(0));
            pile.items.clear();
            piles.add(pile);
            for (Set<BlockPos> part : parts.subList(1, parts.size())) {
                Pile split = new Pile(store.nextId++, pile.key, List.copyOf(part), List.of());
                split.store = store;
                store.piles.put(split.id, split);
                for (BlockPos p : part) {
                    store.index.put(p, split.id);
                }
                piles.add(split);
            }
            for (ItemStack stack : stacks) {
                Pile best = null;
                double bestFill = Double.MAX_VALUE;
                for (Pile p : piles) {
                    int cap = p.capacity();
                    if (p.items.size() < cap) {
                        double fill = (double) p.items.size() / cap;
                        if (fill < bestFill) {
                            bestFill = fill;
                            best = p;
                        }
                    }
                }
                if (best == null) {
                    spill(level, pos, stack);
                } else {
                    best.items.add(stack);
                }
            }
            for (Pile p : piles) {
                compact(p);
                stamp(level, p);
            }
        }
        refreshLooks(level, store, touched);
        DATA.markDirty(level);
    }

    /**
     * Merges like stacks, then pads to the pile's size. A random-slot pile (the default, like Better Storage crates) then
     * scatters its stacks across every slot, so a big pile can't be kept sorted; otherwise the biggest totals go first.
     */
    public static void compact(Pile pile) {
        Map<String, Integer> totals = new HashMap<>();
        List<ItemStack> merged = new ArrayList<>();
        for (ItemStack stack : pile.items) {
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack rest = stack.copy();
            for (ItemStack into : merged) {
                if (rest.isEmpty()) {
                    break;
                }
                if (ItemStack.isSameItemSameComponents(into, rest) && into.getCount() < into.getMaxStackSize()) {
                    int move = Math.min(rest.getCount(), into.getMaxStackSize() - into.getCount());
                    into.grow(move);
                    rest.shrink(move);
                }
            }
            if (!rest.isEmpty()) {
                merged.add(rest);
            }
        }
        for (ItemStack stack : merged) {
            totals.merge(sortKey(stack), stack.getCount(), Integer::sum);
        }
        merged.sort(Comparator.comparingInt((ItemStack s) -> -totals.get(sortKey(s)))
            .thenComparing(CratePiles::sortKey)
            .thenComparingInt(s -> -s.getCount()));
        pile.items.clear();
        pile.items.addAll(merged);
        pile.fit();
        if (Crates.settings(pile.key).randomSlots()) {
            java.util.Collections.shuffle(pile.items, java.util.concurrent.ThreadLocalRandom.current());
            pile.setChanged();
        }
    }

    private static String sortKey(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()) + "|" + stack.getComponentsPatch().hashCode();
    }

    /**
     * Puts as much of {@code stack} as fits into the container, filling like stacks first; returns what is left. New stacks
     * go into the first empty slots, or into random empty slots of a random-slot pile.
     */
    public static ItemStack insert(Container container, ItemStack stack) {
        ItemStack rest = stack.copy();
        int size = container.getContainerSize();
        for (int i = 0; i < size && !rest.isEmpty(); i++) {
            ItemStack in = container.getItem(i);
            if (!in.isEmpty() && ItemStack.isSameItemSameComponents(in, rest)) {
                int room = Math.min(in.getMaxStackSize(), container.getMaxStackSize()) - in.getCount();
                if (room > 0) {
                    int move = Math.min(room, rest.getCount());
                    ItemStack grown = in.copy();
                    grown.grow(move);
                    container.setItem(i, grown);
                    rest.shrink(move);
                }
            }
        }
        List<Integer> empty = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            empty.add(i);
        }
        if (container instanceof Pile pile && Crates.settings(pile.key).randomSlots()) {
            java.util.Collections.shuffle(empty, java.util.concurrent.ThreadLocalRandom.current());
        }
        for (int i : empty) {
            if (rest.isEmpty()) {
                break;
            }
            if (container.getItem(i).isEmpty() && container.canPlaceItem(i, rest)) {
                int move = Math.min(rest.getCount(), Math.min(rest.getMaxStackSize(), container.getMaxStackSize()));
                container.setItem(i, rest.split(move));
            }
        }
        return rest;
    }

    private static List<Set<BlockPos>> parts(Set<BlockPos> positions) {
        List<Set<BlockPos>> parts = new ArrayList<>();
        Set<BlockPos> left = new HashSet<>(positions);
        while (!left.isEmpty()) {
            BlockPos start = left.iterator().next();
            Set<BlockPos> part = new HashSet<>();
            Deque<BlockPos> queue = new ArrayDeque<>();
            queue.add(start);
            left.remove(start);
            while (!queue.isEmpty()) {
                BlockPos at = queue.poll();
                part.add(at);
                for (Direction dir : Direction.values()) {
                    BlockPos next = at.relative(dir);
                    if (left.remove(next)) {
                        queue.add(next);
                    }
                }
            }
            parts.add(part);
        }
        return parts;
    }

    /** Writes the pile id into each crate's block entity. */
    private static void stamp(ServerLevel level, Pile pile) {
        for (BlockPos p : pile.positions) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof CrateBlockEntity be && be.pileId != pile.id) {
                be.pileId = pile.id;
                be.markSaved();
            }
        }
    }

    /** Sets the six joined sides of each crate at or beside {@code around} that is still in a pile. */
    private static void refreshLooks(ServerLevel level, Store store, Iterable<BlockPos> around) {
        for (BlockPos p : around) {
            Long id = store.index.get(p);
            if (id == null || !level.isLoaded(p)) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            if (!(state.getBlock() instanceof CrateBlock)) {
                continue;
            }
            BlockState next = state;
            for (Direction dir : Direction.values()) {
                BooleanProperty prop = CrateBlock.SIDES.get(dir);
                next = next.setValue(prop, id.equals(store.index.get(p.relative(dir))));
            }
            if (next != state) {
                level.setBlock(p, next, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void spill(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (!stack.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
        }
    }

    /** One pile: its crates and its stacks, seen as a single container. */
    public static final class Pile implements Container {
        static final Codec<Pile> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("id").forGetter(p -> p.id),
            Codec.STRING.fieldOf("key").forGetter(p -> p.key),
            BlockPos.CODEC.listOf().fieldOf("crates").forGetter(p -> List.copyOf(p.positions)),
            ItemStack.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Pile::saved),
            Codec.LONG.optionalFieldOf("last_shuffle", NEVER).forGetter(p -> p.lastShuffle)
        ).apply(i, (id, key, crates, items, last) -> {
            Pile pile = new Pile(id, key, crates, items);
            pile.lastShuffle = last;
            return pile;
        }));

        final long id;
        final String key;
        final Set<BlockPos> positions = new HashSet<>();
        final List<ItemStack> items = new ArrayList<>();
        /** Game time of the last open that reshuffled this pile, or {@link #NEVER}. */
        long lastShuffle = NEVER;
        Store store;

        Pile(long id, String key, List<BlockPos> positions, List<ItemStack> items) {
            this.id = id;
            this.key = key;
            this.positions.addAll(positions);
            for (ItemStack stack : items) {
                this.items.add(stack.copy());
            }
        }

        private List<ItemStack> saved() {
            List<ItemStack> out = new ArrayList<>();
            for (ItemStack stack : this.items) {
                if (!stack.isEmpty()) {
                    out.add(stack);
                }
            }
            return out;
        }

        public long id() {
            return this.id;
        }

        public int crates() {
            return this.positions.size();
        }

        public int capacity() {
            return Crates.settings(this.key).slotsPerCrate() * this.positions.size();
        }

        /** Pads with empty slots up to the capacity, and drops empty slots past it. */
        void fit() {
            int capacity = capacity();
            while (this.items.size() < capacity) {
                this.items.add(ItemStack.EMPTY);
            }
            while (this.items.size() > capacity && this.items.get(this.items.size() - 1).isEmpty()) {
                this.items.remove(this.items.size() - 1);
            }
        }

        @Override
        public int getContainerSize() {
            fit();
            return this.items.size();
        }

        @Override
        public boolean isEmpty() {
            for (ItemStack stack : this.items) {
                if (!stack.isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            fit();
            return slot >= 0 && slot < this.items.size() ? this.items.get(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            fit();
            if (slot < 0 || slot >= this.items.size()) {
                return ItemStack.EMPTY;
            }
            ItemStack out = ContainerHelper.removeItem(this.items, slot, count);
            if (!out.isEmpty()) {
                setChanged();
            }
            return out;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            fit();
            if (slot < 0 || slot >= this.items.size()) {
                return ItemStack.EMPTY;
            }
            return ContainerHelper.takeItem(this.items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            fit();
            if (slot >= 0 && slot < this.items.size()) {
                this.items.set(slot, stack);
                setChanged();
            }
        }

        @Override
        public void setChanged() {
            if (this.store != null && this.store.level != null) {
                DATA.markDirty(this.store.level);
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            this.items.clear();
            fit();
            setChanged();
        }
    }

    /** All piles in one level, plus a crate-to-pile index rebuilt on load. */
    static final class Store {
        static final Codec<Store> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("next").forGetter(s -> s.nextId),
            Pile.CODEC.listOf().fieldOf("piles").forGetter(s -> List.copyOf(s.piles.values()))
        ).apply(i, Store::new));

        long nextId;
        final Map<Long, Pile> piles = new LinkedHashMap<>();
        final Map<BlockPos, Long> index = new HashMap<>();
        ServerLevel level;

        Store() {
            this(1L, List.of());
        }

        Store(long nextId, List<Pile> piles) {
            this.nextId = nextId;
            for (Pile pile : piles) {
                pile.store = this;
                this.piles.put(pile.id, pile);
                for (BlockPos p : pile.positions) {
                    this.index.put(p, pile.id);
                }
                this.nextId = Math.max(this.nextId, pile.id + 1);
            }
        }
    }
}
