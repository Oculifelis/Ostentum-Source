package com.ostentum.weapon;

import com.fundamentum.gauntlet.Gauntlets;
import com.fundamentum.gauntlet.Gauntlets.Finisher;
import com.fundamentum.gauntlet.Gauntlets.GauntletDefinition;
import com.ostentum.Ostentum;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The gauntlets, all on Fundamentum's gauntlet type (combo punches, a finisher on the last one). Combo length, window
 * and the finisher's damage, effect and knockback are in {@code fundamentum/gauntlets/<name>.json}; the finisher extras
 * here read {@code ostentum/weapon_tricks/<name>.json}.
 * <ul>
 *   <li>Breeze Gauntlets (trial chamber vaults): the finisher blows a gust ({@code gust_radius}, {@code gust_push},
 *   {@code gust_lift}) that throws everything near the target away.</li>
 *   <li>Golem Fists (trial chamber vaults): slow and heavy, the finisher tosses the target up ({@code toss}).</li>
 *   <li>Studded Leather Gloves (crafted): quick, light combos of four.</li>
 *   <li>Slime Gauntlets (crafted): the finisher bounces the target up and away ({@code bounce_lift},
 *   {@code bounce_push}).</li>
 *   <li>Copper Gauntlets (crafted): each finisher builds charge; once {@code charges} finishers have landed, the next
 *   one discharges a shock ({@code shock_damage}) that hops to one more mob within {@code hop_radius}, like the
 *   Weathervane Spear.</li>
 *   <li>Amethyst Gauntlets (crafted): the third hit rings, hurting mobs within {@code ring_radius} of the target for
 *   {@code ring_damage}.</li>
 * </ul>
 */
public final class OstentumGauntlets {
    public static final DeferredItem<Item> BREEZE = gauntlet("breeze_gauntlets", 5.0, -2.2, 520, Rarity.RARE);
    public static final DeferredItem<Item> GOLEM = gauntlet("golem_fists", 7.0, -2.8, 760, Rarity.RARE);
    public static final DeferredItem<Item> STUDDED = gauntlet("studded_leather_gloves", 2.0, -1.8, 180, Rarity.COMMON);
    public static final DeferredItem<Item> SLIME = gauntlet("slime_gauntlets", 3.0, -2.0, 260, Rarity.COMMON);
    public static final DeferredItem<Item> COPPER = gauntlet("copper_gauntlets", 4.0, -2.1, 340, Rarity.UNCOMMON);
    public static final DeferredItem<Item> AMETHYST = gauntlet("amethyst_gauntlets", 4.5, -2.1, 400, Rarity.UNCOMMON);

    /** Copper Gauntlets: finishers landed since the last shock, per player. */
    private static final Map<UUID, Integer> CHARGE = new ConcurrentHashMap<>();

    private static DeferredItem<Item> gauntlet(String name, double damage, double speed, int durability, Rarity rarity) {
        return Ostentum.ITEMS.registerSimpleItem(name, p -> p.durability(durability).rarity(rarity).enchantable(12)
            .attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage - 1.0,
                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed,
                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    static void init(IEventBus modBus) {
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(OstentumGauntlets::define));   // item holders bind after construction
    }

    /** Code defaults; the data files override the numbers and keep these hooks. */
    private static void define() {
        Gauntlets.register(BREEZE.get(), new GauntletDefinition(3, 20, 0, new Finisher(1.4, null, 0, 0, 0.4), false)
            .withHook(OstentumGauntlets::gust));
        Gauntlets.register(GOLEM.get(), new GauntletDefinition(2, 24, 0, new Finisher(1.8, null, 0, 0, 0.3), false)
            .withHook(OstentumGauntlets::toss));
        Gauntlets.register(STUDDED.get(), new GauntletDefinition(4, 18, 0, new Finisher(1.3, null, 0, 0, 0.3), false));
        Gauntlets.register(SLIME.get(), new GauntletDefinition(3, 20, 0, new Finisher(1.2, null, 0, 0, 0.2), false)
            .withHook(OstentumGauntlets::bounce));
        Gauntlets.register(COPPER.get(), new GauntletDefinition(3, 20, 0, new Finisher(1.3, null, 0, 0, 0.3), false)
            .withHook(OstentumGauntlets::discharge));
        Gauntlets.register(AMETHYST.get(), new GauntletDefinition(3, 20, 0, new Finisher(1.3, null, 0, 0, 0.3), false)
            .withHook(OstentumGauntlets::ring));
    }

    /** Breeze finisher: a gust that throws everything near the target away from the puncher. */
    static void gust(Player puncher, LivingEntity target, ItemStack stack, GauntletDefinition def) {
        if (!(puncher.level() instanceof ServerLevel level)) {
            return;
        }
        double radius = WeaponTricks.get(BREEZE, "gust_radius", 3.0);
        double push = WeaponTricks.get(BREEZE, "gust_push", 1.1);
        double lift = WeaponTricks.get(BREEZE, "gust_lift", 0.45);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != puncher && e.isAlive() && !puncher.isAlliedTo(e))) {
            Vec3 away = e.position().subtract(puncher.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 1.0E-4) {
                continue;
            }
            away = away.normalize().scale(push);
            e.push(away.x, lift, away.z);
            e.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.GUST, target.getX(), target.getY(0.5), target.getZ(), 1, 0, 0, 0, 0);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST,
            SoundSource.PLAYERS, 0.8F, 1.1F);
    }

    /** Golem finisher: the target is thrown up, the way an iron golem tosses what it hits. */
    static void toss(Player puncher, LivingEntity target, ItemStack stack, GauntletDefinition def) {
        if (!(puncher.level() instanceof ServerLevel level)) {
            return;
        }
        target.push(0, WeaponTricks.get(GOLEM, "toss", 0.8), 0);
        target.hurtMarked = true;
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.IRON_GOLEM_ATTACK,
            SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Slime finisher: the target bounces up and away from the puncher. */
    static void bounce(Player puncher, LivingEntity target, ItemStack stack, GauntletDefinition def) {
        if (!(puncher.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 away = target.position().subtract(puncher.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(WeaponTricks.get(SLIME, "bounce_push", 0.9));
        target.push(away.x, WeaponTricks.get(SLIME, "bounce_lift", 0.7), away.z);
        target.hurtMarked = true;
        level.sendParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getY(0.5), target.getZ(), 14, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SLIME_JUMP,
            SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Copper finisher: builds charge; a full charge shocks the target and hops to one more mob. */
    static void discharge(Player puncher, LivingEntity target, ItemStack stack, GauntletDefinition def) {
        if (!(puncher.level() instanceof ServerLevel level)) {
            return;
        }
        int needed = Math.max(1, WeaponTricks.get(COPPER, "charges", 2));
        int now = CHARGE.merge(puncher.getUUID(), 1, Integer::sum);
        if (now <= needed) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.5), target.getZ(), 4 * now, 0.2, 0.2, 0.2, 0.05);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.COPPER_HIT,
                SoundSource.PLAYERS, 0.8F, 0.8F + 0.3F * now);
            return;
        }
        CHARGE.remove(puncher.getUUID());
        float shock = (float) WeaponTricks.get(COPPER, "shock_damage", 4.0);
        double hop = WeaponTricks.get(COPPER, "hop_radius", 5.0);
        LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(hop),
                e -> e != target && e != puncher && e.isAlive() && !e.isAlliedTo(puncher))
            .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(target))).orElse(null);
        Vec3 at = target.getBoundingBox().getCenter();
        target.hurtServer(level, level.damageSources().lightningBolt(), shock);
        SpearArcs.send(level, puncher.getEyePosition(), at, SpearArcs.SHOCK);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.2);
        if (next != null) {
            Vec3 to = next.getBoundingBox().getCenter();
            next.hurtServer(level, level.damageSources().lightningBolt(), shock);
            SpearArcs.send(level, at, to, SpearArcs.HOP);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 16, 0.3, 0.3, 0.3, 0.2);
        }
        level.playSound(null, target.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    /** Amethyst finisher: the third hit rings and hurts the mobs around the target. */
    static void ring(Player puncher, LivingEntity target, ItemStack stack, GauntletDefinition def) {
        if (!(puncher.level() instanceof ServerLevel level)) {
            return;
        }
        double radius = WeaponTricks.get(AMETHYST, "ring_radius", 2.5);
        float damage = (float) WeaponTricks.get(AMETHYST, "ring_damage", 2.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != puncher && e != target && e.isAlive() && !puncher.isAlliedTo(e))) {
            e.hurtServer(level, level.damageSources().playerAttack(puncher), damage);
        }
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.AMETHYST_SHARD),
            target.getX(), target.getY(0.5), target.getZ(), 20, 0.4, 0.3, 0.4, 0.15);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS, 1.4F, 1.2F);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
            SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private OstentumGauntlets() {}
}
