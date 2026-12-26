package com.ostentum.weapon;

import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.RegistryObject;

/** 2.0.0's checks for the bows' own arrows and the Slowlight Hourglass, run from WeaponTest. */
final class ArrowLooksTest {
    private ArrowLooksTest() {}

    static void run(ServerLevel level, FakePlayer player, BiConsumer<String, Boolean> check) {
        bow(level, player, check, BloomBow.BOW, ArrowLooks.BLOOM.get(), BloomBow.TAG);
        bow(level, player, check, VoidstringBow.BOW, ArrowLooks.VOIDSTRING.get(), VoidstringBow.TAG);

        ItemStack crossbow = new ItemStack(BastionCrossbow.CROSSBOW.get());
        Projectile shot = BastionCrossbow.CROSSBOW.get().createProjectile(level, player, crossbow, new ItemStack(Items.ARROW), false);
        check.accept("bastion crossbow: a new crossbow fires its own bolt at once, bolt tag and owner kept, nothing stored on it",
            shot.getType() == ArrowLooks.BASTION.get() && shot.getTags().contains(BastionCrossbow.BOLT_TAG) && shot.getOwner() == player
                && untouched(crossbow));

        hourglass(level, player, check);
    }

    /** True when {@code stack} carries nothing a fresh one of its item lacks (no ageing or other data written). */
    private static boolean untouched(ItemStack stack) {
        return ItemStack.matches(stack, new ItemStack(stack.getItem()));
    }

    private static void bow(ServerLevel level, FakePlayer player, BiConsumer<String, Boolean> check, RegistryObject<BowItem> item,
            net.minecraft.world.entity.EntityType<?> type, String tag) {
        ItemStack bow = new ItemStack(item.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        Arrow plain = new Arrow(level, player);
        plain.setCritArrow(true);
        AbstractArrow shot = item.get().customArrow(plain);
        SpectralArrow spectral = new SpectralArrow(level, player);
        AbstractArrow kept = item.get().customArrow(spectral);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        String name = item.getId().getPath();
        check.accept(name + ": a new bow fires its own arrow at once, tag, crit and owner kept, nothing stored on the bow", shot.getType() == type && shot.getTags().contains(tag)
            && shot.isCritArrow() && shot.getOwner() == player && untouched(bow));
        check.accept(name + ": spectral arrows keep their own look", kept == spectral);
    }

    private static void hourglass(ServerLevel level, FakePlayer player, BiConsumer<String, Boolean> check) {
        ItemStack glass = new ItemStack(SlowlightHourglass.HOURGLASS.get());
        int full = SlowlightHourglass.fullTicks();
        boolean empty = SlowlightHourglass.stage(glass) == 0 && !SlowlightHourglass.full(glass);
        SlowlightHourglass.fill(glass, full / 2);
        int half = SlowlightHourglass.stage(glass);
        SlowlightHourglass.fill(glass, full);
        check.accept("slowlight hourglass fills through its four stages (0, " + half + ", " + SlowlightHourglass.stage(glass) + ")",
            empty && half == 1 && SlowlightHourglass.stage(glass) == 3 && SlowlightHourglass.full(glass));
        check.accept("a void death is never stopped", !SlowlightHourglass.save(player, List.of(glass), level.damageSources().fellOutOfWorld()));
        player.setHealth(0.5F);
        boolean saved = SlowlightHourglass.save(player, List.of(glass), level.damageSources().generic());
        check.accept("a full hourglass takes a killing hit, leaves " + SlowlightHourglass.healthAfter() + " health and empties",
            saved && player.getHealth() == SlowlightHourglass.healthAfter() && SlowlightHourglass.charge(glass) == 0);
        check.accept("an empty hourglass saves nothing", !SlowlightHourglass.save(player, List.of(glass), level.damageSources().generic()));
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        check.accept("slowlight hourglass recipe loaded", level.getServer().getRecipeManager().getRecipes().stream()
            .anyMatch(r -> r.getId().equals(com.ostentum.Ostentum.id("slowlight_hourglass"))));
    }
}
