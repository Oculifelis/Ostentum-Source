package com.ostentum;

import com.fundamentum.creature.CreatureTypes;
import com.fundamentum.hook.Hooks;
import com.fundamentum.config.FConfig;
import com.fundamentum.effect.Effects;
import com.fundamentum.event.Events;
import com.fundamentum.event.FEvents;
import com.fundamentum.port.FId;
import com.fundamentum.port.FVanilla;
import com.fundamentum.shield.ShieldStats;
import com.fundamentum.shield.Shields;
import com.fundamentum.moon.Moon;
import com.fundamentum.moon.Moons;
import com.fundamentum.moon.NightEvents;
import com.fundamentum.mount.Mounts;
import com.fundamentum.sickness.Sickness;
import com.fundamentum.summon.Summons;
import com.ostentum.relic.Relics;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Dev-only quick test, run by the dev server when -Dostentum.selftest=true (see build.gradle). Prints one
 * "OSTENTUM SELFTEST" line per check, then stops the server. Never runs in a player's game.
 */
public final class SelfTest {
    private SelfTest() {}

    static void init() {
        if (Boolean.getBoolean("ostentum.selftest")) {
            NeoForge.EVENT_BUS.addListener(SelfTest::run);
        }
    }

    private static int failed;


    private static long ostentumItemStats() {
        return com.fundamentum.item.ItemStats.TABLE.rawEntries().keySet().stream().filter(k -> k.getNamespace().equals("ostentum")).count();
    }

    /** Items whose applied (data) main-hand damage/speed differ from the values their code builds, as "name a/b vs c/d". */
    private static String weaponStatsOff(Item[] items) {
        StringBuilder off = new StringBuilder();
        for (Item item : items) {
            double[] applied = weaponStats(new ItemStack(item), false);
            double[] code = weaponStats(new ItemStack(item), true);
            if (Math.abs(applied[0] - code[0]) > 1e-4 || Math.abs(applied[1] - code[1]) > 1e-4) {
                off.append(off.length() == 0 ? "" : ", ").append(item).append(' ').append(applied[0]).append('/').append(applied[1])
                    .append(" vs ").append(code[0]).append('/').append(code[1]);
            }
        }
        return off.toString();
    }

    /** Main-hand attack damage and speed totals (player base 1 and 4 included); {@code code} reads the item's own component. */
    private static double[] weaponStats(ItemStack stack, boolean code) {
        net.minecraft.world.item.component.ItemAttributeModifiers mods = code
            ? stack.getItem().components().getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
                net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
            : stack.getAttributeModifiers();
        double damage = 1, speed = 4;
        for (var e : mods.modifiers()) {
            if (e.slot() != net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND) continue;
            if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) damage += e.modifier().amount();
            if (e.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)) speed += e.modifier().amount();
        }
        return new double[] {damage, speed};
    }
    /** The guide pages ship as Fundamentum guide files: they all parse, and every item they name exists. */
    private static void check(String what, boolean ok) {
        if (!ok) {
            failed++;
        }
        System.out.println("OSTENTUM SELFTEST " + (ok ? "PASS " : "FAIL ") + what);
    }

    /** A check that needs the ostentum_test world pack (the dev self-test world has it); skipped in a world without it. */
    private static void packCheck(MinecraftServer server, String what, boolean ok) {
        if (server.getPackRepository().getSelectedIds().contains("file/ostentum_test")) {
            check(what, ok);
        } else {
            skip(what, "the ostentum_test world pack is not loaded");
        }
    }

    private static int skipped;

    /** A check this headless test cannot make, with the reason; counted apart, so DONE stays honest. */
    private static void skip(String what, String why) {
        skipped++;
        System.out.println("OSTENTUM SELFTEST SKIP " + what + " (" + why + ")");
    }

    /** Boss relics: the 3x3 places its frame and clears it, a frame breaks the relic, both bosses give one. */
    private static void relics(ServerLevel level, FakePlayer player, BlockPos centre) {
        check("relic block entity covers all three relics", Relics.RELIC.get().isValid(Relics.WITHER_RELIC.get().defaultBlockState())
            && Relics.RELIC.get().isValid(Relics.ELDER_GUARDIAN_RELIC.get().defaultBlockState())
            && Relics.RELIC.get().isValid(Relics.WARDEN_RELIC.get().defaultBlockState())
            && Relics.RELIC.get().isValid(Relics.DRAGON_RELIC.get().defaultBlockState()));
        // relic items an earlier run left lying here (the dev world is kept between runs) would be counted as drops
        level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(centre).inflate(4)).forEach(net.minecraft.world.entity.Entity::discard);
        BlockState relic = Relics.DRAGON_RELIC.get().defaultBlockState();
        level.setBlock(centre, relic, Block.UPDATE_ALL);
        relic.getBlock().setPlacedBy(level, centre, relic, player, new ItemStack(Relics.DRAGON_RELIC_ITEM.get()));
        check("dragon relic places 8 frame blocks", frames(level, centre) == 8);
        check("dragon relic has its block entity", level.getBlockEntity(centre) instanceof com.ostentum.relic.RelicBlockEntity);
        level.removeBlock(centre, false);
        check("frame clears once the centre is gone (left " + frames(level, centre) + ")", frames(level, centre) == 0);

        level.setBlock(centre, relic, Block.UPDATE_ALL);
        relic.getBlock().setPlacedBy(level, centre, relic, player, new ItemStack(Relics.DRAGON_RELIC_ITEM.get()));
        BlockPos corner = centre.offset(1, 0, 1);
        BlockState frame = level.getBlockState(corner);
        frame.getBlock().playerWillDestroy(level, corner, frame, player);
        level.removeBlock(corner, false);
        check("breaking a frame breaks the relic", level.getBlockState(centre).isAir() && frames(level, centre) == 0);
        long dropped = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(centre).inflate(3))
            .stream().filter(e -> e.getItem().is(Relics.DRAGON_RELIC_ITEM.get())).count();
        check("and drops it (" + dropped + ")", dropped == 1);

        // the bosses are killed for real (vanilla death and loot path), not handed a hand-made event: a posted event
        // only proves the handler, not that the game ever calls it the way the check assumes
        // crates: Better Storage style random slots, switched by "random_slots" in the pile data
        BlockPos crateAt = centre.above(20);
        net.minecraft.server.level.ServerLevel crateLevel = (net.minecraft.server.level.ServerLevel) level;
        net.minecraft.world.level.block.Block wood = com.ostentum.crate.Crates.BLOCKS_BY_TIER.get("crate").get();
        crateLevel.setBlock(crateAt, wood.defaultBlockState(), 3);
        crateLevel.setBlock(crateAt.east(), wood.defaultBlockState(), 3);
        com.ostentum.crate.CratePiles.Pile crates = com.ostentum.crate.CratePiles.pileAt(crateLevel, crateAt);
        check("crates keep random slots by data", com.ostentum.crate.Crates.settings(wood).randomSlots());
        if (crates != null) {
            com.ostentum.crate.CratePiles.insert(crates, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            com.ostentum.crate.CratePiles.insert(crates, new ItemStack(net.minecraft.world.item.Items.DIRT, 32));
            java.util.Set<Integer> spots = new java.util.HashSet<>();
            for (int n = 0; n < 8; n++) {
                com.ostentum.crate.CratePiles.compact(crates);
                for (int i = 0; i < crates.getContainerSize(); i++) {
                    if (crates.getItem(i).is(net.minecraft.world.item.Items.COBBLESTONE)) {
                        spots.add(i);
                    }
                }
            }
            int kept = 0;
            for (int i = 0; i < crates.getContainerSize(); i++) {
                kept += crates.getItem(i).getCount();
            }
            check("opening a pile scatters its stacks (" + spots.size() + " spots in 8 opens, " + kept + " of 96 kept, "
                + crates.getContainerSize() + " slots)", spots.size() > 1 && kept == 96);
        } else {
            check("two crates make a pile", false);
        }
        crateLevel.removeBlock(crateAt.east(), false);
        crateLevel.removeBlock(crateAt, false);

        BlockPos sky = centre.above(8);
        var wither = EntityType.WITHER.create(level, EntitySpawnReason.COMMAND);
        wither.snapTo(sky, 0, 0);
        level.addFreshEntity(wither);
        boolean witherHit = wither.hurtServer(level, level.damageSources().playerAttack(player), 10000f);
        long witherRelics = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(sky).inflate(4))
            .stream().filter(e -> e.getItem().is(Relics.WITHER_RELIC_ITEM.get())).count();
        check("a wither killed by a player drops its relic (hit " + witherHit + ", dead " + wither.isDeadOrDying()
            + ", relics " + witherRelics + ")", wither.isDeadOrDying() && witherRelics == 1);
        wither.discard();
        level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(sky).inflate(4)).forEach(Entity::discard);

        var elder = EntityType.ELDER_GUARDIAN.create(level, EntitySpawnReason.COMMAND);
        elder.snapTo(sky, 0, 0);
        level.addFreshEntity(elder);
        boolean elderHit = elder.hurtServer(level, level.damageSources().playerAttack(player), 10000f);
        long elderRelics = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(sky).inflate(4))
            .stream().filter(e -> e.getItem().is(Relics.ELDER_GUARDIAN_RELIC_ITEM.get())).count();
        check("an elder guardian killed by a player drops its relic (hit " + elderHit + ", dead " + elder.isDeadOrDying()
            + ", relics " + elderRelics + ")", elder.isDeadOrDying() && elderRelics == 1);
        elder.discard();
        var warden = EntityType.WARDEN.create(level, EntitySpawnReason.COMMAND);
        warden.snapTo(sky, 0, 0);
        level.addFreshEntity(warden);
        boolean wardenHit = warden.hurtServer(level, level.damageSources().playerAttack(player), 10000f);
        long wardenRelics = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(sky).inflate(4))
            .stream().filter(e -> e.getItem().is(Relics.WARDEN_RELIC_ITEM.get())).count();
        check("a warden killed by a player drops its relic (hit " + wardenHit + ", dead " + warden.isDeadOrDying()
            + ", relics " + wardenRelics + ")", warden.isDeadOrDying() && wardenRelics == 1);
        warden.discard();
        level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(sky).inflate(4)).forEach(Entity::discard);

        var dragon = EntityType.ENDER_DRAGON.create(level, EntitySpawnReason.COMMAND);
        dragon.snapTo(sky, 0, 0);
        level.addFreshEntity(dragon);
        player.getInventory().clearContent();
        boolean dragonHit = dragon.hurtServer(level, level.damageSources().playerAttack(player), 10000f);
        check("a dragon killed by a player gives its killer the relic (hit " + dragonHit + ")",
            player.getInventory().contains(new ItemStack(Relics.DRAGON_RELIC_ITEM.get())));
        dragon.discard();
    }

    /** Crate piles (1.10.0): touching crates of one kind share one storage sized from data, and split when broken. */
    private static void crates(ServerLevel level) {
        int tiers = com.ostentum.crate.Crates.PILE_DATA.rawEntries().size();
        check("crate pile data ships " + tiers + " tiers", tiers == 9);
        Block wood = com.ostentum.crate.Crates.BLOCKS_BY_TIER.get("crate").get();
        Block copper = com.ostentum.crate.Crates.BLOCKS_BY_TIER.get("copper_crate").get();
        com.ostentum.crate.Crates.Settings ws = com.ostentum.crate.Crates.settings(wood);
        com.ostentum.crate.Crates.Settings cs = com.ostentum.crate.Crates.settings(copper);
        check("crate settings from data (wood " + ws.slotsPerCrate() + "/" + ws.maxCrates() + ", copper " + cs.slotsPerCrate() + ")",
            ws.slotsPerCrate() == 18 && ws.maxCrates() == 125 && cs.slotsPerCrate() == 27 && !ws.key().equals(cs.key()));
        BlockPos a = new BlockPos(24, 230, 24);
        BlockPos b = a.east();
        BlockPos c = b.east();
        BlockPos d = c.east();
        level.setBlock(a, wood.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(c, wood.defaultBlockState(), Block.UPDATE_ALL);
        var pa = com.ostentum.crate.CratePiles.pileAt(level, a);
        var pc = com.ostentum.crate.CratePiles.pileAt(level, c);
        check("two crates apart are two piles", pa != null && pc != null && pa != pc);
        level.setBlock(b, wood.defaultBlockState(), Block.UPDATE_ALL);
        var joined = com.ostentum.crate.CratePiles.pileAt(level, b);
        check("a crate between them joins all three (" + (joined == null ? "none" : joined.crates() + " crates, " + joined.capacity() + " slots") + ")",
            joined != null && joined == com.ostentum.crate.CratePiles.pileAt(level, a) && joined == com.ostentum.crate.CratePiles.pileAt(level, c)
                && joined.crates() == 3 && joined.capacity() == 54);
        check("a joined crate shows the join on its side", level.getBlockState(b).getValue(com.ostentum.crate.CrateBlock.SIDES.get(net.minecraft.core.Direction.EAST)));
        level.setBlock(d, copper.defaultBlockState(), Block.UPDATE_ALL);
        var pd = com.ostentum.crate.CratePiles.pileAt(level, d);
        check("a copper crate does not join wood crates", pd != null && pd != joined && pd.crates() == 1 && pd.capacity() == 27);
        if (joined != null) {
            ItemStack left = com.ostentum.crate.CratePiles.insert(joined, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            check("the pile takes items", left.isEmpty() && !joined.isEmpty());
            check("every crate of the pile shows the same storage", level.getBlockEntity(a) instanceof com.ostentum.crate.CrateBlockEntity ca
                && level.getBlockEntity(c) instanceof com.ostentum.crate.CrateBlockEntity cc && !ca.isEmpty() && !cc.isEmpty());
        }
        level.setBlock(b, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        var na = com.ostentum.crate.CratePiles.pileAt(level, a);
        var nc = com.ostentum.crate.CratePiles.pileAt(level, c);
        check("breaking the middle crate splits the pile", na != null && nc != null && na != nc && na.crates() == 1 && nc.crates() == 1);
        long cobble = 0;
        for (var p : new com.ostentum.crate.CratePiles.Pile[] {na, nc}) {
            if (p != null) {
                for (int i = 0; i < p.getContainerSize(); i++) {
                    if (p.getItem(i).is(net.minecraft.world.item.Items.COBBLESTONE)) {
                        cobble += p.getItem(i).getCount();
                    }
                }
            }
        }
        long dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(b).inflate(3)).stream()
            .filter(e -> e.getItem().is(net.minecraft.world.item.Items.COBBLESTONE)).mapToLong(e -> e.getItem().getCount()).sum();
        check("no items lost in the split (" + cobble + " kept, " + dropped + " dropped)", cobble + dropped == 64);
        for (BlockPos p : List.of(a, c, d)) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(b).inflate(4)).forEach(e -> e.discard());
    }

    /**
     * Crates reroll on every open: a four-crate pile (two pages) is opened 200 times through the block's own use path,
     * and every slot must take an item, fall empty and change between opens, with nothing lost or added.
     */
    private static void crateReroll(ServerLevel level, FakePlayer player, BlockPos at) {
        Block wood = com.ostentum.crate.Crates.BLOCKS_BY_TIER.get("crate").get();
        List<BlockPos> line = List.of(at, at.east(), at.east(2), at.east(3));
        for (BlockPos p : line) {
            level.setBlock(p, wood.defaultBlockState(), Block.UPDATE_ALL);
        }
        com.ostentum.crate.CratePiles.Pile pile = com.ostentum.crate.CratePiles.pileAt(level, at);
        if (pile == null || pile.crates() != 4) {
            check("four crates make one pile for the reroll test", false);
            return;
        }
        pile.clearContent();
        Item[] kinds = {Items.COBBLESTONE, Items.DIRT, Items.STONE, Items.OAK_LOG, Items.OAK_PLANKS, Items.SAND, Items.GRAVEL,
            Items.GLASS, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.COAL, Items.REDSTONE, Items.BONE, Items.STRING,
            Items.FEATHER, Items.GUNPOWDER, Items.WHEAT, Items.PAPER, Items.BRICK};
        java.util.Map<Item, Integer> want = new java.util.HashMap<>();
        for (int k = 0; k < kinds.length; k++) {
            com.ostentum.crate.CratePiles.insert(pile, new ItemStack(kinds[k], k + 1));
            want.put(kinds[k], k + 1);
        }
        int size = pile.getContainerSize();
        boolean[] held = new boolean[size];
        boolean[] empty = new boolean[size];
        boolean[] changed = new boolean[size];
        Item[] last = null;
        int opens = 200;
        int badTotals = 0;
        int viewOff = 0;
        for (int n = 0; n < opens; n++) {
            BlockPos crate = line.get(n % line.size());
            level.getBlockState(crate).useWithoutItem(level, player,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(crate), net.minecraft.core.Direction.UP, crate, false));
            Item[] now = new Item[size];
            java.util.Map<Item, Integer> got = new java.util.HashMap<>();
            for (int i = 0; i < size; i++) {
                ItemStack stack = pile.getItem(i);
                now[i] = stack.isEmpty() ? Items.AIR : stack.getItem();
                if (stack.isEmpty()) {
                    empty[i] = true;
                } else {
                    held[i] = true;
                    got.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
                if (last != null && last[i] != now[i]) {
                    changed[i] = true;
                }
            }
            if (!got.equals(want)) {
                badTotals++;
            }
            if (n == 0 && level.getBlockEntity(crate) instanceof com.ostentum.crate.CrateBlockEntity be) {
                com.ostentum.crate.CrateMenu menu = new com.ostentum.crate.CrateMenu(0, player.getInventory(), be);
                for (int i = 0; i < com.ostentum.crate.CrateMenu.PAGE; i++) {
                    if (!ItemStack.matches(menu.getSlot(i).getItem(), pile.getItem(i))) {
                        viewOff++;
                    }
                }
            }
            last = now;
        }
        int neverHeld = 0, neverEmpty = 0, neverChanged = 0, secondPage = 0;
        for (int i = 0; i < size; i++) {
            neverHeld += held[i] ? 0 : 1;
            neverEmpty += empty[i] ? 0 : 1;
            neverChanged += changed[i] ? 0 : 1;
            secondPage += i >= com.ostentum.crate.CrateMenu.PAGE && held[i] ? 1 : 0;
        }
        check("a crate pile has " + size + " slots over two pages", size == 72);
        check("every crate slot takes an item across " + opens + " opens (" + neverHeld + " never did)", neverHeld == 0);
        check("every crate slot falls empty across " + opens + " opens (" + neverEmpty + " never did)", neverEmpty == 0);
        check("every crate slot changes between opens (" + neverChanged + " never did)", neverChanged == 0);
        check("the second page gets items too (" + secondPage + " of " + (size - com.ostentum.crate.CrateMenu.PAGE) + " slots)",
            secondPage == size - com.ostentum.crate.CrateMenu.PAGE);
        check("rerolling keeps every stored item (" + badTotals + " of " + opens + " opens lost or added some)", badTotals == 0);
        check("the crate screen shows the rerolled slots (" + viewOff + " of " + com.ostentum.crate.CrateMenu.PAGE + " off)", viewOff == 0);
        player.closeContainer();
        pile.clearContent();
        for (BlockPos p : line) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /**
     * The data limits on reshuffling: shipped files keep it on with no cooldown, "reshuffle": false keeps a pile's order
     * across opens, and "reshuffle_cooldown" keeps it inside the window and lets it reshuffle once the window has passed.
     */
    private static void crateReshuffleLimits(ServerLevel level, BlockPos at) {
        Block wood = com.ostentum.crate.Crates.BLOCKS_BY_TIER.get("crate").get();
        List<BlockPos> line = List.of(at, at.east());
        for (BlockPos p : line) {
            level.setBlock(p, wood.defaultBlockState(), Block.UPDATE_ALL);
        }
        com.ostentum.crate.CratePiles.Pile pile = com.ostentum.crate.CratePiles.pileAt(level, at);
        if (pile == null || pile.crates() != 2) {
            check("two crates make one pile for the reshuffle limit test", false);
            return;
        }
        com.ostentum.crate.Crates.Settings shipped = com.ostentum.crate.Crates.settings(wood);
        check("shipped crate data reshuffles on open with no cooldown (" + shipped.reshuffle() + ", "
            + shipped.reshuffleCooldown() + ")", shipped.reshuffle() && shipped.reshuffleCooldown() == 0);
        com.ostentum.crate.Crates.Settings bare = com.ostentum.crate.Crates.fromJson("ostentum_test:bare",
            com.google.gson.JsonParser.parseString("{}").getAsJsonObject());
        check("crate data without the fields defaults to reshuffle on, cooldown 0",
            bare.reshuffle() && bare.reshuffleCooldown() == 0);
        pile.clearContent();
        Item[] kinds = {Items.COBBLESTONE, Items.DIRT, Items.STONE, Items.OAK_LOG, Items.SAND, Items.GRAVEL, Items.GLASS,
            Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.COAL, Items.REDSTONE, Items.BONE, Items.STRING};
        for (int k = 0; k < kinds.length; k++) {
            com.ostentum.crate.CratePiles.insert(pile, new ItemStack(kinds[k], k + 1));
        }

        com.ostentum.crate.Crates.Settings off = com.ostentum.crate.Crates.fromJson("ostentum_test:off",
            com.google.gson.JsonParser.parseString("{\"reshuffle\": false}").getAsJsonObject());
        check("\"reshuffle\": false reads as off", !off.reshuffle());
        List<ItemStack> before = slots(pile);
        int offShuffled = 0, offMoved = 0;
        for (int n = 0; n < 50; n++) {
            offShuffled += com.ostentum.crate.CratePiles.opened(pile, off, 1000L + n * 200L) ? 1 : 0;
            offMoved += sameSlots(before, slots(pile)) ? 0 : 1;
        }
        check("with reshuffle off, 50 opens keep every slot in place (" + offShuffled + " reshuffled, " + offMoved
            + " moved)", offShuffled == 0 && offMoved == 0);

        com.ostentum.crate.Crates.Settings cool = com.ostentum.crate.Crates.fromJson("ostentum_test:cool",
            com.google.gson.JsonParser.parseString("{\"reshuffle_cooldown\": 100}").getAsJsonObject());
        check("\"reshuffle_cooldown\": 100 reads as 100 ticks", cool.reshuffle() && cool.reshuffleCooldown() == 100);
        long t0 = 50_000L;
        boolean first = com.ostentum.crate.CratePiles.opened(pile, cool, t0);
        check("the first open of a pile with a cooldown reshuffles it", first);
        List<ItemStack> held = slots(pile);
        int inside = 0, insideMoved = 0;
        for (long dt = 1; dt < 100; dt += 7) {
            inside += com.ostentum.crate.CratePiles.opened(pile, cool, t0 + dt) ? 1 : 0;
            insideMoved += sameSlots(held, slots(pile)) ? 0 : 1;
        }
        inside += com.ostentum.crate.CratePiles.opened(pile, cool, t0 + 99) ? 1 : 0;
        insideMoved += sameSlots(held, slots(pile)) ? 0 : 1;
        check("opens inside the 100 tick cooldown keep the last order (" + inside + " reshuffled, " + insideMoved
            + " moved)", inside == 0 && insideMoved == 0);
        boolean after = com.ostentum.crate.CratePiles.opened(pile, cool, t0 + 100);
        int changedAfter = sameSlots(held, slots(pile)) ? 0 : 1;
        long t = t0 + 100;
        for (int n = 0; n < 5; n++) {
            t += 100;
            List<ItemStack> was = slots(pile);
            after &= com.ostentum.crate.CratePiles.opened(pile, cool, t);
            changedAfter += sameSlots(was, slots(pile)) ? 0 : 1;
        }
        check("opens once the cooldown has passed reshuffle again (" + changedAfter + " of 6 changed the order)",
            after && changedAfter >= 5);
        boolean blocked = !com.ostentum.crate.CratePiles.opened(pile, cool, t + 1);
        check("a reshuffle after the window starts a new cooldown", blocked);
        int total = 0;
        for (ItemStack stack : slots(pile)) {
            total += stack.getCount();
        }
        check("the reshuffle limits keep every stored item (" + total + " of 105)", total == 105);

        pile.clearContent();
        for (BlockPos p : line) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static List<ItemStack> slots(net.minecraft.world.Container container) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            out.add(container.getItem(i).copy());
        }
        return out;
    }

    private static boolean sameSlots(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!ItemStack.matches(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static int frames(ServerLevel level, BlockPos centre) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-1, 0, -1), centre.offset(1, 0, 1))) {
            n += level.getBlockState(p).is(Relics.DRAGON_RELIC_FRAME.get()) ? 1 : 0;
        }
        return n;
    }

    private static void guidePages(java.nio.file.Path dir, java.util.Map<com.fundamentum.port.FId, String> pages) throws java.io.IOException {
        try (var files = java.nio.file.Files.walk(dir)) {
            for (java.nio.file.Path f : (Iterable<java.nio.file.Path>) files.filter(p -> p.toString().endsWith(".md"))::iterator) {
                String rel = dir.relativize(f).toString().replace(java.io.File.separatorChar, '/');
                pages.put(com.fundamentum.port.FId.tryOf("ostentum:" + rel.substring(0, rel.length() - 3)), java.nio.file.Files.readString(f));
            }
        }
    }

    /** The guide: every page parses on Fundamentum's guide reader with no problems, the book is there, and every item it shows is registered. */
    private static void guide() {
        String root = "assets/ostentum/fundamentum/guide";
        java.util.Map<com.fundamentum.port.FId, String> pages = new java.util.TreeMap<>();
        String chapters = null;
        try {
            java.net.URL url = SelfTest.class.getClassLoader().getResource(root + "/chapters.json");
            java.nio.file.Path dir = java.nio.file.Path.of(url.toURI()).getParent();
            chapters = java.nio.file.Files.readString(dir.resolve("chapters.json"));
            guidePages(dir, pages);
            // a compat whip's page ships in resourcepacks/<modid>, which CompatWhips.packs offers only while the whip is registered
            java.util.Map<String, Boolean> packs = java.util.Map.of(com.ostentum.whip.CompatWhips.BOP, com.ostentum.whip.CompatWhips.WILLOW_WHIP != null,
                com.ostentum.whip.CompatWhips.RU, com.ostentum.whip.CompatWhips.WISTERIA_WHIP != null);
            for (java.util.Map.Entry<String, Boolean> pack : packs.entrySet()) {
                java.net.URL meta = SelfTest.class.getClassLoader().getResource("resourcepacks/" + pack.getKey() + "/pack.mcmeta");
                check("guide pack for " + pack.getKey() + " ships", meta != null);
                if (meta != null && pack.getValue())
                    guidePages(java.nio.file.Path.of(meta.toURI()).getParent().resolve(root), pages);
            }
        } catch (Exception e) {
            check("guide files readable (" + e + ")", false);
            return;
        }
        com.fundamentum.guide.Guides.Library lib = com.fundamentum.guide.Guides.build(pages, java.util.Map.of("ostentum", chapters));
        check("guide parses with no problems " + lib.problems(), lib.problems().isEmpty());
        com.fundamentum.guide.Guides.Book book = lib.books().get("ostentum");
        check("guide book has " + (book == null ? 0 : book.chapters().size()) + " chapters, " + lib.pages().size() + " pages",
            book != null && book.chapters().size() >= 8 && lib.pages().size() >= 60);
        java.util.Set<String> known = new java.util.HashSet<>();
        BuiltInRegistries.ITEM.keySet().forEach(k -> known.add(k.toString()));
        java.util.Set<String> missing = new java.util.TreeSet<>();
        for (com.fundamentum.guide.GuidePage page : lib.pages().values()) {
            java.util.List<com.fundamentum.port.FId> shown = new java.util.ArrayList<>(page.items());
            if (page.icon() != null) shown.add(page.icon());
            for (com.fundamentum.guide.GuidePage.Block b : page.blocks())
                if (b instanceof com.fundamentum.guide.GuidePage.ItemEmbed embed) shown.addAll(embed.items());
            for (com.fundamentum.port.FId id : shown) if (!known.contains(id.toString())) missing.add(page.id() + " " + id);
        }
        if (book != null) for (com.fundamentum.guide.Guides.Chapter c : book.chapters())
            if (c.icon() != null && !known.contains(c.icon().toString())) missing.add("chapter " + c.id() + " " + c.icon());
        check("guide items all registered " + missing, missing.isEmpty());
    }

    // Thaumaturge aspects ship as its base_aspects data map, loaded only with Thaumaturge: every Ostentum item has some
    /** Data pass 2: elements, mob affinities, weapon traits, damage classes, spear throws, Better Combat files. */
    private static void fundamentumPass(MinecraftServer server, ServerLevel level) {
        java.util.function.Function<String, ItemStack> item = id -> new ItemStack(BuiltInRegistries.ITEM.getValue(Ostentum.id(id)));
        java.util.function.Function<String, TagKey<Item>> ftag = p -> TagKey.create(Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("fundamentum", p));
        String[][] elements = {{"element/fire", "hearthblade", "blaze_whip", "comet_flail"}, {"element/soul_fire", "soul_hearthblade"},
            {"soul_fire_weapons", "soul_hearthblade"}, {"element/ice", "frostbite_hatchet"}, {"element/electric", "weathervane_spear", "thunderstorm_whip"},
            {"element/earth", "quake_hammer"}, {"element/shadow", "voidstring_bow", "echo_blade"},
            {"element/water", "sea_scythe", "untamed_sea_whip", "fisher_kings_trident", "coral_trident", "abyssal_trident", "prismarine_throwing_knives"},
            {"element/air", "breeze_whip"}, {"element/prismatic", "amethyst_scythe", "amethyst_whip"}, {"element/arcane", "ender_shuriken", "ender_whip", "end_rift_whip"},
            {"weapon/hammer", "quake_hammer"}, {"weapon/bow", "bloom_bow", "voidstring_bow"}, {"weapon/crossbow", "bastion_crossbow", "engineers_crossbow"},
            {"weapon/dagger", "prismarine_throwing_knives"}, {"weapon/parrying", "duelists_saber"}, {"weapon/thrown", "frostbite_hatchet", "echorang", "coral_trident"},
            {"weapon/spear", "fisher_kings_trident"}, {"class/thrower", "wooden_boomerang", "shulkerang", "frostbite_hatchet", "ender_shuriken"},
            {"class/ranger", "bloom_bow", "voidstring_bow", "bastion_crossbow", "engineers_crossbow"}};
        for (String[] row : elements) {
            List<String> missing = new ArrayList<>();
            for (int i = 1; i < row.length; i++) {
                if (!item.apply(row[i]).is(ftag.apply(row[0]))) {
                    missing.add(row[i]);
                }
            }
            check("#fundamentum:" + row[0] + " holds " + (row.length - 1) + " Ostentum items" + (missing.isEmpty() ? "" : ", missing " + missing), missing.isEmpty());
        }
        check("the Hearthblade is not soul fire", !item.apply("hearthblade").is(ftag.apply("element/soul_fire")));

        // mob affinities: data/ostentum/data_maps/entity_type/element_affinity.json
        var sources = level.damageSources();
        Object[][] affinities = {{com.ostentum.entity.ModEntities.DRAGONLING.get(), sources.onFire(), 0.5f}, {com.ostentum.entity.ModEntities.DRAGONLING.get(), sources.freeze(), -0.5f},
            {com.ostentum.entity.ModEntities.SKY_DOLPHIN.get(), sources.lightningBolt(), -0.5f}, {com.ostentum.entity.ModEntities.SKY_DOLPHIN.get(), new net.minecraft.world.damagesource.DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(net.minecraft.resources.ResourceKey.create(Registries.DAMAGE_TYPE, net.minecraft.resources.Identifier.fromNamespaceAndPath("fundamentum", "water")))), 0.5f},
            {com.ostentum.entity.ModEntities.BITE_BAT.get(), sources.wither(), 0.5f}};
        for (Object[] row : affinities) {
            EntityType<?> type = (EntityType<?>) row[0];
            Entity e = type.create(level, EntitySpawnReason.COMMAND);
            float got = e instanceof LivingEntity living ? com.fundamentum.element.ElementAffinities.resolve(living, (net.minecraft.world.damagesource.DamageSource) row[1]).resistance() : Float.NaN;
            check(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath() + " affinity to " + ((net.minecraft.world.damagesource.DamageSource) row[1]).getMsgId() + " is " + got,
                Math.abs(got - (float) row[2]) < 1e-4);
            if (e != null) {
                e.discard();
            }
        }

        // weapon traits: data/ostentum/fundamentum/trait_assign and the Resonance trait
        String[][] traits = {{"duelists_saber", "fundamentum:backstab", "fundamentum:duelist"}, {"prismarine_throwing_knives", "fundamentum:bleed"},
            {"sea_scythe", "fundamentum:sweeping"}, {"bastion_crossbow", "fundamentum:piercing"},
            {"quake_hammer", "fundamentum:concussive", "fundamentum:shield_breaker", "fundamentum:weight"}, {"frostbite_hatchet", "fundamentum:shield_breaker"},
            {"weathervane_spear", "fundamentum:mounted_charge"}, {"pathfinders_glaive", "fundamentum:mounted_charge"}, {"comet_flail", "fundamentum:concussive"},
            {"echo_blade", "fundamentum:armour_piercing"}, {"amethyst_scythe", "ostentum:resonance"}, {"amethyst_whip", "ostentum:resonance"}};
        for (String[] row : traits) {
            List<String> missing = new ArrayList<>();
            for (int i = 1; i < row.length; i++) {
                if (com.fundamentum.trait.Traits.active(item.apply(row[0]), net.minecraft.resources.Identifier.parse(row[i])) == null) {
                    missing.add(row[i]);
                }
            }
            check(row[0] + " has " + (row.length - 1) + " traits" + (missing.isEmpty() ? "" : ", missing " + missing), missing.isEmpty());
        }
        check("the Resonance trait's function loads", server.getFunctions().get(Ostentum.id("trait/resonance")).isPresent());

        // thrown spears: data/ostentum/fundamentum/spear_throws
        for (String spear : List.of("weathervane_spear", "pathfinders_glaive")) {
            var def = com.fundamentum.spear.Spears.THROWS.get(Ostentum.id(spear));
            check(spear + " can be thrown" + (def == null ? "" : " (" + def.damage() + " damage, sneak " + def.sneak() + ")"), def != null && def.damage() > 0 && def.sneak());
        }

        // Better Combat attack files ship for every melee weapon that had none
        List<String> noFile = new ArrayList<>();
        for (String w : List.of("quake_hammer", "duelists_saber", "frostbite_hatchet", "prismarine_throwing_knives", "weathervane_spear", "pathfinders_glaive",
                "fisher_kings_trident", "coral_trident", "abyssal_trident", "amethyst_scythe", "comet_flail")) {
            if (server.getResourceManager().getResource(Ostentum.id("weapon_attributes/" + w + ".json")).isEmpty()) {
                noFile.add(w);
            }
        }
        check("Better Combat weapon_attributes ship" + (noFile.isEmpty() ? "" : ", missing " + noFile), noFile.isEmpty());

        // the Guardian Totem's save sets the killer on soul fire for its weapon_tricks ticks
        check("guardian totem soul fire ticks " + Minions.totemSoulFireTicks(), Minions.totemSoulFireTicks() == 100);
        var zombie = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        if (zombie != null) {
            zombie.snapTo(0.5, 240, 0.5, 0, 0);
            level.addFreshEntity(zombie);
            com.fundamentum.api.SoulFire.ignite(zombie, Minions.totemSoulFireTicks());
            check("soul fire from the totem reads as soul fire", com.fundamentum.api.SoulFire.isSoulBurning(zombie));
            zombie.discard();
        }
    }

    private static void thaumAspects() {
        if (!net.neoforged.fml.ModList.get().isLoaded("thaumaturge")) {
            skip("thaumaturge aspects", "Thaumaturge not installed");
            return;
        }
        var type = net.neoforged.neoforge.registries.RegistryManager.getDataMap(Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("thaumaturge", "base_aspects"));
        List<String> bare = new ArrayList<>();
        int with = 0;
        for (Item i : BuiltInRegistries.ITEM) {
            var key = BuiltInRegistries.ITEM.getKey(i);
            if (!key.getNamespace().equals("ostentum")) continue;
            if (type != null && i.builtInRegistryHolder().getData(type) != null) with++;
            else bare.add(key.getPath());
        }
        check("thaumaturge aspects on " + with + " items" + (bare.isEmpty() ? "" : ", none on " + bare), type != null && with > 0 && bare.isEmpty());
    }

    private static void slipstreamShield(FakePlayer player) {
        ItemStack shield = new ItemStack(FVanilla.item(FId.of("ostentum:slipstream_shield")));
        ShieldStats stats = Shields.stats(shield);
        check("Slipstream Shield has its own guard and projectile parry",
            shield.getMaxDamage() == 480 && stats != null && stats.blockDelayTicks() == 3
                && stats.parry() != null && stats.parry().reflect() && stats.speedWhileBlocking() > 0.2);
        var setting = FConfig.of("ostentum:event_rules").bool("second_wind");
        boolean previous = setting.get();
        boolean usedDefault = setting.isDefault();
        String effect = "ostentum:second_wind";
        try {
            setting.set(false);
            FEvents.post(new Events.ShieldBlocked(player, shield, 4, false));
            check("the shield gives no speed with Second Wind off", Effects.level(player, effect) == 0);
            setting.set(true);
            FEvents.post(new Events.ShieldBlocked(player, new ItemStack(Items.SHIELD), 4, false));
            FEvents.post(new Events.ShieldBlocked(player, shield, 3, false));
            check("Second Wind requires the upgraded shield and a heavy block", Effects.level(player, effect) == 0);
            FEvents.post(new Events.ShieldBlocked(player, shield, 4, false));
            check("the Slipstream Shield earns Second Wind", Effects.level(player, effect) == 1);
        } finally {
            Effects.remove(player, effect);
            if (usedDefault) setting.reset();
            else setting.set(previous);
        }
    }

    // elytra looks (data/ostentum/recipe/*_elytra_smithing.json): each Slowlight mosaic glass smiths an elytra into its
    // look, keeping damage, enchantments and name, and the next glass swaps the look on the same elytra
    private static void elytraLooks(MinecraftServer server, ServerLevel level) {
        String[][] looks = {{"warped_mosaic_glass", "stained_glass_elytra"}, {"soul_mosaic_glass", "crystal_feather_elytra"},
            {"crimson_mosaic_glass", "hardlight_elytra"}, {"magma_mosaic_glass", "shattered_mirror_elytra"}};
        var unbreaking = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING);
        ItemStack wings = new ItemStack(Items.ELYTRA);
        wings.setDamageValue(123);
        wings.enchant(unbreaking, 3);
        wings.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Test Wings"));
        String before = "minecraft:elytra";
        for (String[] look : looks) {
            Item glass = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("slowlight", look[0]));
            var input = new net.minecraft.world.item.crafting.SmithingRecipeInput(new ItemStack(glass), wings, new ItemStack(Items.AMETHYST_SHARD));
            var holder = server.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMITHING, input, level);
            ItemStack out = holder.map(h -> h.value().assemble(input)).orElse(ItemStack.EMPTY);
            var eq = out.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
            String asset = eq == null || eq.assetId().isEmpty() ? "none" : eq.assetId().get().identifier().toString();
            var model = out.get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
            boolean kept = out.is(Items.ELYTRA) && out.getDamageValue() == 123 && out.getEnchantments().getLevel(unbreaking) == 3
                && out.has(net.minecraft.core.component.DataComponents.GLIDER) && "Test Wings".equals(out.getHoverName().getString())
                && eq != null && eq.slot() == EquipmentSlot.CHEST;
            check("elytra look " + look[1] + " from " + look[0] + " over " + before + " (asset " + asset + ", model " + model + ", damage "
                + out.getDamageValue() + ", unbreaking " + out.getEnchantments().getLevel(unbreaking) + ")",
                holder.isPresent() && asset.equals("ostentum:" + look[1]) && model != null && model.toString().equals("ostentum:elytra_look/" + look[1]) && kept);
            if (!out.isEmpty()) {
                wings = out;
                before = asset;
            }
        }
    }

    private static void run(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        try {
            // mounts, hooks and summons are checked by using them (behaviour(), phase two), not by their data being there
            check("glimmer moon loaded", Moons.get(Glimmer.MOON).isPresent());
            for (String slot : List.of("mount", "hook", "summon")) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("curios", slot));
                long n = BuiltInRegistries.ITEM.stream().filter(i -> new ItemStack(i).is(tag) && BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("ostentum")).count();
                check("curios tag " + slot + " has " + n, n > 0);
            }
            long recipes = server.getRecipeManager().getRecipes().stream().filter(r -> r.id().identifier().getNamespace().equals("ostentum")).count();
            check("recipes loaded: " + recipes, recipes == 86 + (com.ostentum.music.NowPlaying.PENDANT_ON ? 1 : 0)
                + (net.neoforged.fml.ModList.get().isLoaded("regions_unexplored") ? 1 : 0) + (net.neoforged.fml.ModList.get().isLoaded("biomesoplenty") ? 1 : 0) + (net.neoforged.fml.ModList.get().isLoaded("thaumaturge") ? 2 : 0));   // compat whip recipes load only with their biome mod; the pendant's recipe is left out of a -Pnopendant build
            guide();
            elytraLooks(server, level);
            thaumAspects();
            fundamentumPass(server, level);
            // the six base whips are Fundamentum whips with their own lengths; the Ender Whip's loot needs an End ship
            List<net.neoforged.neoforge.registries.DeferredItem<Item>> whips = new java.util.ArrayList<>(List.of(com.ostentum.whip.OstentumWhips.VINE_WHIP,
                com.ostentum.whip.OstentumWhips.WEEPING_VINE_WHIP, com.ostentum.whip.OstentumWhips.TWISTING_VINE_WHIP,
                com.ostentum.whip.OstentumWhips.GLOW_BERRY_WHIP, com.ostentum.whip.OstentumWhips.SILK_WHIP, com.ostentum.whip.OstentumWhips.ENDER_WHIP));
            com.ostentum.whip.more.MoreWhips.ALL.forEach(e -> whips.add(e.item()));
            for (var whip : whips) {
                var def = com.fundamentum.whip.Whips.definition(new ItemStack(whip.get()));
                check(whip.getId().getPath() + " is a whip (" + (def == null ? "none" : def.tuning.length() + " blocks") + ")",
                    def != null && def.texture.getPath().endsWith(whip.getId().getPath() + ".png"));
            }
            TagKey<Item> whipTag = TagKey.create(Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("fundamentum", "whips"));
            check("all 18 whips in #fundamentum:whips", whips.stream().allMatch(w -> new ItemStack(w.get()).is(whipTag)) && whips.size() == 18);
            // whip ability numbers come from data/ostentum/ostentum/whip_abilities; the test run adds a world pack
            // (ostentum_test) that overrides the Thunderstorm Whip's hop count
            check("whip ability table ships " + com.ostentum.whip.WhipAbilities.TABLE.rawEntries().size() + " whips", com.ostentum.whip.WhipAbilities.TABLE.rawEntries().size() == 16);
            check("shipped whip ability value read (blaze burn " + com.ostentum.whip.WhipAbilities.get("blaze_whip", "burn_seconds", -1) + ")",
                com.ostentum.whip.WhipAbilities.get("blaze_whip", "burn_seconds", -1) == 4);
            packCheck(server, "datapack whip ability override wins (thunderstorm hops " + com.ostentum.whip.WhipAbilities.get("thunderstorm_whip", "hops", -1)
                + ", range " + com.ostentum.whip.WhipAbilities.get("thunderstorm_whip", "hop_range", -1.0) + ")",
                com.ostentum.whip.WhipAbilities.get("thunderstorm_whip", "hops", -1) == 7 && com.ostentum.whip.WhipAbilities.get("thunderstorm_whip", "hop_range", -1.0) == 5.0);
            // weapon attack values ship as Fundamentum item_stats (data/ostentum/fundamentum/item_stats); the test
            // pack (ostentum_test) sets the Echo Blade to 20 damage
            check("weapon item_stats ship " + ostentumItemStats() + " weapons", ostentumItemStats() == 10);
            String statsOff = weaponStatsOff(new Item[] {com.ostentum.weapon.DuelistsSaber.SABER.get(), com.ostentum.weapon.Hearthblade.HEARTHBLADE.get(), com.ostentum.weapon.Hearthblade.SOUL.get(), com.ostentum.weapon.FrostbiteHatchet.HATCHET.get(), com.ostentum.weapon.DelversPick.PICK.get(), com.ostentum.weapon.DelversPick.DORMANT.get(), com.ostentum.weapon.DelversPick.SHOVEL.get(), com.ostentum.weapon.DelversPick.DORMANT_SHOVEL.get(), com.ostentum.weapon.QuakeHammer.HAMMER.get()});
            check("shipped weapon item_stats match the code values" + (statsOff.isEmpty() ? "" : ": " + statsOff), statsOff.isEmpty());
            double[] echo = weaponStats(new ItemStack(com.ostentum.weapon.EchoBlade.BLADE.get()), false);
            packCheck(server, "datapack weapon item_stats override wins (echo blade " + echo[0] + " " + echo[1] + ")", Math.abs(echo[0] - 20) < 1e-6 && Math.abs(echo[1] - 1.6) < 1e-6);
            check("no End ship at 0 64 0 in the overworld", !com.ostentum.whip.EndShipLoot.onShip(level, new BlockPos(0, 64, 0)));
            // Thunderstorm Whip (1.8.5): its arcs need a clear line from one creature to the next
            {
                BlockPos at = new BlockPos(8, 230, 8);
                var a = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                var b = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                a.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                b.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 3.5, 0, 0);
                boolean open = com.ostentum.whip.more.ThunderstormWhip.inSight(level, a, b);
                for (int y = 0; y < 3; y++) {
                    level.setBlock(at.offset(0, y, 2), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                }
                boolean walled = com.ostentum.whip.more.ThunderstormWhip.inSight(level, a, b);
                for (int y = 0; y < 3; y++) {
                    level.setBlock(at.offset(0, y, 2), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
                check("thunderstorm arcs see through air (" + open + ") but not a wall (" + walled + ")", open && !walled);
            }
            Moon enchanted = Moons.get(Enchanted.MOON).orElse(null);
            check("enchanted moon loaded", enchanted != null);
            check("enchanted moon tint shifts", enchanted != null && enchanted.fog().colorAt(0) != enchanted.fog().colorAt(4));
            check("harvest moon loaded", Moons.get(Harvest.MOON).isPresent());
            check("siege event loaded", NightEvents.get(Siege.EVENT).isPresent());
            crates(level);

            // the sky darkens on the next ticks, and moons shine only once it is dark: finish in phase two
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 18000");
            // Fundamentum 1.16.0: a moonrise listener that throws is logged against its mod and the others still run
            guardListeners();
            check("raise enchanted", Moons.raise(level, Enchanted.MOON));
        } catch (Throwable t) {
            failed++;
            System.out.println("OSTENTUM SELFTEST FAIL exception " + t);
            t.printStackTrace(System.out);
        }
        NeoForge.EVENT_BUS.addListener(SelfTest::tick);
    }

    private static int ticks;
    private static final List<String> risen = new ArrayList<>();
    private static final List<String> errors = new ArrayList<>();
    private static Moons.Listener thrower;
    private static Moons.Listener after;
    private static org.apache.logging.log4j.core.appender.AbstractAppender catcher;

    /** One listener that throws on purpose, registered before one that works, and the ERROR lines caught as they come. */
    private static void guardListeners() {
        catcher = new org.apache.logging.log4j.core.appender.AbstractAppender("ostentum-selftest", null, null, true) {
            @Override
            public void append(org.apache.logging.log4j.core.LogEvent e) {
                if (e.getLevel() == org.apache.logging.log4j.Level.ERROR) {
                    errors.add(e.getMessage().getFormattedMessage());
                }
            }
        };
        catcher.start();
        ((org.apache.logging.log4j.core.Logger) org.apache.logging.log4j.LogManager.getRootLogger()).addAppender(catcher);
        thrower = new Moons.Listener() {
            @Override
            public void onRise(ServerLevel level, Moon moon) {
                throw new IllegalStateException("OSTENTUM SELFTEST deliberate moonrise failure");
            }
        };
        after = new Moons.Listener() {
            @Override
            public void onRise(ServerLevel level, Moon moon) {
                risen.add(moon.id());
            }
        };
        Moons.addListener(thrower);
        Moons.addListener(after);
    }

    private static void guardChecks() {
        // reaching this tick at all means the throw did not take the server tick down, as it did at 14:20 on 10-29
        check("the listener after a throwing one still ran (saw " + risen + ")", risen.contains(Enchanted.MOON));
        String line = errors.stream().filter(e -> e.contains("moon rise listener")).findFirst().orElse("");
        check("moonrise ERROR names the mod: " + line, line.contains("mod 'ostentum'") && line.contains(Enchanted.MOON));
        Moons.removeListener(thrower);
        Moons.removeListener(after);
        ((org.apache.logging.log4j.core.Logger) org.apache.logging.log4j.LogManager.getRootLogger()).removeAppender(catcher);
        catcher.stop();
    }

    private static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (++ticks != 40) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        try {
            // Enchanted Moon: an enchantment under it spends no levels
            check("night now (dark outside " + level.isDarkOutside() + ")", Moons.isNight(level));
            check("enchanted is up", Enchanted.up(level));
            guardChecks();
            FakePlayer player = FakePlayerFactory.getMinecraft(level);
            slipstreamShield(player);
            player.experienceLevel = 5;
            player.onEnchantmentPerformed(new ItemStack(Items.IRON_SWORD), 3);
            check("free enchanting keeps 5 levels (has " + player.experienceLevel + ")", player.experienceLevel == 5);

            // Harvest Moon: ripe wheat drops twice, unripe wheat does not
            check("raise harvest", Moons.raise(level, Harvest.MOON));
            BlockPos pos = new BlockPos(0, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0), 0);
            BlockState ripe = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7);
            check("ripe wheat doubles", drops(level, pos, ripe) == 4);
            check("young wheat does not", drops(level, pos, Blocks.WHEAT.defaultBlockState()) == 1);
            Moons.clear(level);
            check("no doubling without the moon", drops(level, pos, ripe) == 2);

            steering(level, player, pos.above());
            behaviour(level, player, pos.above());

            relics(level, player, pos.above(3));
            crateReroll(level, player, pos.offset(-40, 30, 0));
            crateReshuffleLimits(level, pos.offset(-40, 30, 4));
            com.ostentum.music.ShelfTest.run(level, player, pos.offset(40, 1, 0), SelfTest::check);   // 1.9.4 record shelves, on a floor of their own off to the side

            // 1.9.0: the special weapons, on a floor of their own high above
            com.ostentum.weapon.WeaponTest.run(level, player, pos.above(24), SelfTest::check, SelfTest::skip);
            {   // 1.9.3: an Ender Whip thrown into an End portal comes back as the End Rift Whip, enchantments kept
                net.minecraft.core.BlockPos rift = pos.above(40);
                level.setBlockAndUpdate(rift, net.minecraft.world.level.block.Blocks.END_PORTAL.defaultBlockState());
                net.minecraft.world.item.ItemStack ender = new net.minecraft.world.item.ItemStack(com.ostentum.whip.OstentumWhips.ENDER_WHIP.get());
                ender.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Rifty"));
                net.minecraft.world.entity.item.ItemEntity thrown = new net.minecraft.world.entity.item.ItemEntity(level, rift.getX() + 0.5, rift.getY() + 0.3, rift.getZ() + 0.5, ender);
                level.addFreshEntity(thrown);
                var travel = new net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent(thrown, net.minecraft.world.level.Level.END);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(travel);
                check("an Ender Whip thrown into an End portal stays and becomes the End Rift Whip, name kept (canceled " + travel.isCanceled() + ", now " + thrown.getItem() + ")", travel.isCanceled()
                    && thrown.getItem().is(com.ostentum.whip.OstentumWhips.END_RIFT_WHIP.get()) && "Rifty".equals(thrown.getItem().getHoverName().getString()));
                net.minecraft.world.entity.item.ItemEntity other = new net.minecraft.world.entity.item.ItemEntity(level, rift.getX() + 0.5, rift.getY() + 0.3, rift.getZ() + 0.5,
                    new net.minecraft.world.item.ItemStack(com.ostentum.whip.OstentumWhips.VINE_WHIP.get()));
                level.addFreshEntity(other);
                var plain = new net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent(other, net.minecraft.world.level.Level.END);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(plain);
                check("another whip thrown into an End portal is left alone", !plain.isCanceled() && other.getItem().is(com.ostentum.whip.OstentumWhips.VINE_WHIP.get()));
                thrown.discard(); other.discard();
                level.setBlockAndUpdate(rift, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                check("the End Rift Whip is hidden from recipe viewers", new net.minecraft.world.item.ItemStack(com.ostentum.whip.OstentumWhips.END_RIFT_WHIP.get())
                    .is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "hidden_from_recipe_viewers"))));
            }


            // 1.4.0: pickaxes crack constructs (Fundamentum creature damage), enchanted golden apples give use sickness
            var golem = EntityType.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            double pick = CreatureTypes.multiplier(golem, level.damageSources().playerAttack(player));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            double sword = CreatureTypes.multiplier(golem, level.damageSources().playerAttack(player));
            check("a pickaxe hits an iron golem x1.5 (" + pick + "), a sword x1 (" + sword + ")", pick == 1.5 && sword == 1.0);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

            check("raise siege", NightEvents.raise(level, Siege.EVENT));
            NightEvents.clear(level);
        } catch (Throwable t) {
            failed++;
            System.out.println("OSTENTUM SELFTEST FAIL exception " + t);
            t.printStackTrace(System.out);
        }
        System.out.println("OSTENTUM SELFTEST DONE failed=" + failed + " skipped=" + skipped);
        server.halt(false);
    }

    /**
     * Fundamentum 1.15.0 steering, as far as a server can check it. The movement itself ({@code Mounts.steerTravel}) is
     * driven directly with the fake player as the rider. Who controls the mount ({@code MobMixin}) needs a real
     * passenger: NeoForge's FakePlayer.startRiding always returns false, so the test calls Entity's own startRiding
     * past that override, and reports a SKIP if the JVM refuses. What only a client shows (prediction, rubber-banding,
     * the camera) is in the play-test plan, fundamentum-steering-playtest.md in the shared notes.
     */
    private static void steering(ServerLevel level, FakePlayer player, BlockPos at) {
        // The real path: the pig saddle in the Curios mount slot, then Mounts.summon, as the V key does. (1.4.0 and
        // before checked a mark the test had set itself, so that check could only pass.)
        player.snapTo(at, 0, 0);
        Pig pig;
        boolean summonedPig = false;
        if (wear(player, "mount", new ItemStack(BuiltInRegistries.ITEM.getOptional(Ostentum.id("pig_saddle")).orElseThrow()))) {
            boolean summoned = Mounts.summon(player);
            if (!(Mounts.active(player) instanceof Pig p)) {
                check("the pig saddle summons a pig (summon returned " + summoned + ")", false);
                wear(player, "mount", ItemStack.EMPTY);
                return;
            }
            pig = p;
            summonedPig = true;
            check("summoning a pig marks it for steering", Mounts.steers(pig));
        } else {
            // the summon itself is checked on a real player by client/SteerTest; the mark here is set by hand only so the
            // travel and controlling-passenger checks below have a marked pig to work on
            skip("summoning a pig marks it for steering", "a FakePlayer has no Curios slots; client/SteerTest checks it");
            pig = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.snapTo(at, 0, 0);
            level.addFreshEntity(pig);
            pig.getPersistentData().putBoolean("fundamentum:mount_steer", true);
        }
        // What the mark is decided on (does vanilla already let the seated rider control it?) cannot be reproduced here:
        // Mounts.summon seats the rider through FakePlayer.startRiding, which refuses, so no summon here is ever controlled
        // by its rider and every one gets marked, a saddled horse included.
        skip("a horse summon is not marked", "the fake rider is never seated inside Mounts.summon, so the horse would be marked too");

        // Walking: faces the rider's look, forward at speed, backward a quarter as fast
        player.setYRot(90.0F);                           // facing -x
        player.setXRot(0.0F);
        player.zza = 1.0F;
        player.xxa = 0.0F;
        pig.setDeltaMovement(Vec3.ZERO);
        Mounts.steerTravel(pig, player);
        double fwd = pig.getDeltaMovement().horizontalDistance();
        check("steered pig turns to the rider's look (yaw " + pig.getYRot() + ")", pig.getYRot() == 90.0F && pig.yBodyRot == 90.0F);
        check("steered pig moves the way the rider looks (dx " + pig.getDeltaMovement().x + ")", pig.getDeltaMovement().x < -1.0E-4
            && Math.abs(pig.getDeltaMovement().z) < Math.abs(pig.getDeltaMovement().x) * 0.01);
        player.zza = -1.0F;
        pig.setDeltaMovement(Vec3.ZERO);
        Mounts.steerTravel(pig, player);
        double back = pig.getDeltaMovement().horizontalDistance();
        check("backing up is slower (" + back + " vs " + fwd + ")", back > 0 && back < fwd * 0.5);
        player.zza = 0.0F;
        pig.setDeltaMovement(Vec3.ZERO);
        Mounts.steerTravel(pig, player);
        check("no keys, no movement", pig.getDeltaMovement().horizontalDistance() < 1.0E-6);

        // Swimming: in water the rider's pitch climbs and dives
        BlockPos pool = at.offset(8, 0, 0);
        for (BlockPos p : BlockPos.betweenClosed(pool.offset(-1, -1, -1), pool.offset(1, 2, 1))) {
            level.setBlock(p, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        }
        Entity dolphinEntity = EntityType.DOLPHIN.create(level, EntitySpawnReason.COMMAND);
        if (dolphinEntity instanceof LivingEntity dolphin) {
            dolphin.snapTo(pool, 0, 0);
            level.addFreshEntity(dolphin);
            dolphin.tick();                              // picks up that it is in water
            player.zza = 1.0F;
            player.setXRot(-45.0F);                      // looking up
            dolphin.setDeltaMovement(Vec3.ZERO);
            Mounts.steerTravel(dolphin, player);
            double up = dolphin.getDeltaMovement().y;
            player.setXRot(45.0F);                       // looking down
            dolphin.setDeltaMovement(Vec3.ZERO);
            Mounts.steerTravel(dolphin, player);
            double down = dolphin.getDeltaMovement().y;
            check("in water, looking up climbs and down dives (" + up + ", " + down + ")", dolphin.isInWater() && up > down + 1.0E-4);
            dolphin.discard();
        }
        player.zza = 0.0F;
        player.setXRot(0.0F);

        // Control: with the rider really seated, the steered pig answers to them; a saddled horse still does through
        // vanilla; an unmarked pig without a stick does not
        if (ride(player, pig)) {
            check("the rider controls a steered pig", pig.getControllingPassenger() == player);
            pig.getPersistentData().putBoolean("fundamentum:mount_steer", false);
            check("an unmarked pig ignores a rider without a stick", pig.getControllingPassenger() == null);
            player.stopRiding();
            Entity horseEntity = EntityType.HORSE.create(level, EntitySpawnReason.COMMAND);
            if (horseEntity instanceof Mob horse) {
                horse.snapTo(at.offset(-8, 0, 0), 0, 0);
                level.addFreshEntity(horse);
                horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                ride(player, horse);
                check("a saddled horse is still vanilla's (controlled " + (horse.getControllingPassenger() == player)
                    + ", not marked " + !Mounts.steers(horse) + ")", horse.getControllingPassenger() == player && !Mounts.steers(horse));
                player.stopRiding();
                horse.discard();
            }
        } else {
            skip("the rider controls a steered pig", "could not seat the FakePlayer past its startRiding override");
        }
        if (summonedPig) {
            Mounts.dismiss(player);
            check("putting the mount away removes it", pig.isRemoved() && Mounts.active(player) == null);
        } else {
            pig.discard();
        }
        wear(player, "mount", ItemStack.EMPTY);
        skip("steering in play", "client prediction, rubber-banding and the camera need a client; see fundamentum-steering-playtest.md");
    }

    /** Puts a stack in the first slot of a Curios slot type; false when the entity has no such slot. */
    /**
     * The things Ostentum adds through Fundamentum, used the way a player uses them. These replaced checks that only
     * asked whether the data was loaded, which passed whether or not the item did anything.
     */
    private static void behaviour(ServerLevel level, FakePlayer player, BlockPos pos) {
        player.snapTo(pos, 0, 0);
        if (wear(player, "mount", ItemStack.EMPTY)) {
            curios(player);
        } else {
            skip("mounts, hooks, wings and summons in use", "a FakePlayer has no Curios slots; client/SteerTest runs them on a real player");
        }
        armourAndFood(level, player, pos);
    }

    /** Mounts, hooks, wings and summons, from their Curios slots, on a real player (client/SteerTest) or one with slots. */
    public static void curios(net.minecraft.server.level.ServerPlayer player) {
        // every saddle summons the vanilla creature it is named after (the name, not the data, says which)
        for (String m : Ostentum.MOUNTS) {
            ItemStack saddle = new ItemStack(BuiltInRegistries.ITEM.getValue(Ostentum.id(m + "_saddle")));
            boolean summoned = wear(player, "mount", saddle) && Mounts.summon(player);
            Entity mount = Mounts.active(player);
            EntityType<?> want = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(m));
            check(m + " saddle summons a " + m + " (got " + (mount == null ? "nothing" : mount.getType()) + ")",
                summoned && mount != null && mount.getType() == want);
            Mounts.dismiss(player);
        }
        wear(player, "mount", ItemStack.EMPTY);

        // every hook fires a hook entity from the hook slot
        for (String h : Ostentum.HOOKS) {
            wear(player, "hook", new ItemStack(BuiltInRegistries.ITEM.getValue(Ostentum.id(h))));
            boolean fired = Hooks.fire(player);
            check(h + " fires a hook (" + Hooks.out(player).size() + " out)", fired && Hooks.out(player).size() == 1);
            Hooks.release(player);
        }
        wear(player, "hook", ItemStack.EMPTY);

        // every summon item calls its creatures on the player's half-second tick (posted by hand: a FakePlayer is not ticked)
        for (String m : Ostentum.SUMMONS) {
            Summons.Def def = Summons.SUMMONS.get(Ostentum.id(m));
            wear(player, "summon", new ItemStack(BuiltInRegistries.ITEM.getValue(Ostentum.id(m))));
            player.tickCount = 10;
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            List<Mob> minions = Summons.minions(player);
            check(m + " calls " + (def == null ? "?" : def.count() + " " + def.entity()) + " (got " + minions.size() + ")",
                def != null && minions.size() == def.count()
                    && minions.stream().allMatch(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).equals(def.entity())));
            Summons.dismiss(player);
        }
        wear(player, "summon", ItemStack.EMPTY);
        System.out.println("OSTENTUM SELFTEST CURIOS DONE failed=" + failed);
    }

    private static void armourAndFood(ServerLevel level, FakePlayer player, BlockPos pos) {
        // netherite armour resists fire: the same burn hurts a zombie in a netherite helmet less (fire skips armour)
        var bare = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        var helmed = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        for (var z : List.of(bare, helmed)) {
            z.snapTo(pos.above(2), 0, 0);
            level.addFreshEntity(z);
        }
        helmed.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        // armour modifiers are applied when the wearer next ticks, as in play
        bare.tick();
        helmed.tick();
        check("a netherite helmet gives fire resistance (" + helmed.getAttributeValue(com.fundamentum.damage.Elements.FIRE.resistance()) + ")",
            helmed.getAttributeValue(com.fundamentum.damage.Elements.FIRE.resistance()) > 0);
        float before = bare.getHealth();
        bare.hurtServer(level, level.damageSources().onFire(), 8f);
        helmed.hurtServer(level, level.damageSources().onFire(), 8f);
        float lostBare = before - bare.getHealth();
        float lostHelmed = before - helmed.getHealth();
        check("a netherite helmet takes the edge off fire (" + lostHelmed + " vs " + lostBare + ")", lostBare > 0 && lostHelmed < lostBare);
        bare.discard();
        helmed.discard();

        // an enchanted golden apple, eaten to the end, makes the next one refuse to be eaten; a plain one does not
        eat(level, player, new ItemStack(Items.GOLDEN_APPLE));
        check("a plain golden apple leaves no sickness", !Sickness.isBlocked(player, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE)));
        eat(level, player, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        ItemStack second = new ItemStack(Items.ENCHANTED_GOLDEN_APPLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, second);
        var result = player.gameMode.useItem(player, level, second, InteractionHand.MAIN_HAND);
        check("the next enchanted golden apple is refused (" + result + ", using " + player.isUsingItem() + ")",
            !player.isUsingItem() && !result.consumesAction());
        player.removeAllEffects();
        player.stopUsingItem();
    }

    /** Eats {@code food} the way a player does: starts using it through the game mode, then finishes the use. */
    private static void eat(ServerLevel level, FakePlayer player, ItemStack food) {
        player.setItemInHand(InteractionHand.MAIN_HAND, food);
        player.gameMode.useItem(player, level, food, InteractionHand.MAIN_HAND);
        try {
            MethodHandles.privateLookupIn(LivingEntity.class, MethodHandles.lookup())
                .findVirtual(LivingEntity.class, "completeUsingItem", MethodType.methodType(void.class)).invoke(player);
        } catch (Throwable t) {
            throw new IllegalStateException("could not finish eating", t);
        }
    }

    private static boolean wear(LivingEntity entity, String slot, ItemStack stack) {
        var inventory = CuriosApi.getCuriosInventoryOrNull(entity);
        var handler = inventory == null ? null : inventory.getCurios().get(slot);
        if (handler == null || handler.getStacks().getSlots() == 0) {
            return false;
        }
        handler.getStacks().setStackInSlot(0, stack);
        return true;
    }

    /** Seats the fake player through Entity.startRiding itself, skipping FakePlayer's override that always refuses. */
    private static boolean ride(FakePlayer player, Entity mount) {
        try {
            MethodHandle start = MethodHandles.privateLookupIn(FakePlayer.class, MethodHandles.lookup()).findSpecial(Entity.class,
                "startRiding", MethodType.methodType(boolean.class, Entity.class, boolean.class, boolean.class), FakePlayer.class);
            return (boolean) start.invoke(player, mount, true, false) && player.getVehicle() == mount;
        } catch (Throwable t) {
            System.out.println("OSTENTUM SELFTEST NOTE could not seat the fake player: " + t);
            return false;
        }
    }

    private static int drops(ServerLevel level, BlockPos pos, BlockState state) {
        List<ItemEntity> list = new ArrayList<>();
        list.add(new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.WHEAT)));
        if (Harvest.ripe(state)) {
            list.add(new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.WHEAT_SEEDS)));
        }
        BlockDropsEvent e = new BlockDropsEvent(level, pos, state, null, list, null, ItemStack.EMPTY);
        NeoForge.EVENT_BUS.post(e);
        return e.getDrops().size();
    }
}
