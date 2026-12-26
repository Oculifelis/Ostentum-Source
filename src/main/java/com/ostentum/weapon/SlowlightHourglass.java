package com.ostentum.weapon;

import com.fundamentum.curios.Slots;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * Slowlight Hourglass (2.0.0): a charm (Curios "charm" slot) that fills while worn, over {@code charge_ticks} (one
 * in-game day). Full, it takes one killing hit for you: you are left at {@code health_after} health and it empties.
 * Damage that bypasses invulnerability (the void, /kill) is never stopped, and a Guardian Totem or a vanilla totem goes
 * first. The fill shows in four pictures (CustomModelData 0-3). Numbers in weapon_tricks/slowlight_hourglass.json.
 */
public final class SlowlightHourglass {
    public static final RegistryObject<Item> HOURGLASS = Weapons.item("slowlight_hourglass", Glass::new, p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final String SLOT = "charm";
    static final String CHARGE = "ostentum_charge";
    static final int STEP = 20;

    static void init() {
        MinecraftForge.EVENT_BUS.addListener(SlowlightHourglass::tick);
        MinecraftForge.EVENT_BUS.addListener(SlowlightHourglass::death);
    }

    static final class Glass extends Item {
        Glass(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, level, lines, flag);
            lines.add(full(stack) ? Component.translatable("tooltip.ostentum.slowlight_hourglass.full").withStyle(ChatFormatting.GOLD)
                : Component.translatable("tooltip.ostentum.slowlight_hourglass.filling", stage(stack) * 100 / 3).withStyle(ChatFormatting.GRAY));
        }
    }

    static int fullTicks() {
        return Math.max(1, WeaponTricks.get(HOURGLASS, "charge_ticks", 24000));
    }

    static float healthAfter() {
        return (float) Math.max(1.0, WeaponTricks.get(HOURGLASS, "health_after", 2.0));
    }

    static int charge(ItemStack stack) {
        return Weapons.data(stack).getInt(CHARGE);
    }

    static boolean full(ItemStack stack) {
        return charge(stack) >= fullTicks();
    }

    /** 0 to 3: the picture the item shows. */
    static int stage(ItemStack stack) {
        int full = fullTicks();
        int charge = Math.min(full, charge(stack));
        return charge >= full ? 3 : (int) ((long) charge * 3 / full);
    }

    /** Sets the charge (clamped) and the picture. */
    static void set(ItemStack stack, int ticks) {
        int value = Math.max(0, Math.min(fullTicks(), ticks));
        Weapons.edit(stack, tag -> tag.putInt(CHARGE, value));
        int stage = stage(stack);
        Weapons.edit(stack, tag -> tag.putInt("CustomModelData", stage));
    }

    static void fill(ItemStack stack, int ticks) {
        if (!full(stack)) {
            set(stack, charge(stack) + ticks);
        }
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (event.phase != TickEvent.Phase.END || player.level().isClientSide() || player.tickCount % STEP != 0) {
            return;
        }
        for (ItemStack stack : Slots.allEquipped(player, SLOT)) {
            if (stack.is(HOURGLASS.get())) {
                fill(stack, STEP);
            }
        }
    }

    private static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player && save(player, Slots.allEquipped(player, SLOT), event.getSource())) {
            event.setCanceled(true);
        }
    }

    /** Spends the first full hourglass in {@code worn} to keep {@code player} alive; false if none can. */
    static boolean save(Player player, List<ItemStack> worn, DamageSource source) {
        if (!(player.level() instanceof ServerLevel level) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        for (ItemStack stack : worn) {
            if (stack.is(HOURGLASS.get()) && full(stack)) {
                set(stack, 0);
                player.setHealth(healthAfter());
                player.invulnerableTime = 20;
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.6F);
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.4, 0.6, 0.4, 0.05);
                return true;
            }
        }
        return false;
    }

    private SlowlightHourglass() { }
}
