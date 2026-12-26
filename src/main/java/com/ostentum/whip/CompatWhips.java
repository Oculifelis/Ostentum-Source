package com.ostentum.whip;

import com.fundamentum.whip.WhipDefinition;
import com.fundamentum.whip.WhipHit;
import com.fundamentum.whip.WhipHooks;
import com.ostentum.Ostentum;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Whips that exist only beside another mod (1.9.10): with Biomes O' Plenty the Willow Whip, with Regions Unexplored the
 * Wisteria Whip. Without that mod the item is never registered, so it has no tab entry, recipe (each recipe carries a
 * mod_loaded condition), tag entry (required: false) or guide entry (a mod flag).
 */
public final class CompatWhips {
    public static final String BOP = "biomesoplenty";
    public static final String RU = "regions_unexplored";

    public static final DeferredItem<Item> WILLOW_WHIP = loaded(BOP)
        ? Ostentum.ITEMS.registerSimpleItem("willow_whip", p -> p.stacksTo(1).enchantable(12)) : null;
    public static final DeferredItem<Item> WISTERIA_WHIP = loaded(RU)
        ? Ostentum.ITEMS.registerSimpleItem("wisteria_whip", p -> p.stacksTo(1).enchantable(12)) : null;

    public static boolean loaded(String modid) {
        // -Dostentum.compatwhips=true (dev whip shots only) registers them without their mods
        return ModList.get().isLoaded(modid) || Boolean.getBoolean("ostentum.compatwhips");
    }

    /**
     * Each compat whip's guide page lives in resourcepacks/<modid> (written by tools/fundamentum_guide.py). That folder is
     * offered as an always-on built-in resource pack only while the whip is registered, so the guide never lists a whip
     * that is not in the game.
     */
    public static void packs(net.neoforged.neoforge.event.AddPackFindersEvent event) {
        if (event.getPackType() != net.minecraft.server.packs.PackType.CLIENT_RESOURCES) return;
        if (WILLOW_WHIP != null) pack(event, BOP, "Biomes O' Plenty");
        if (WISTERIA_WHIP != null) pack(event, RU, "Regions Unexplored");
    }

    private static void pack(net.neoforged.neoforge.event.AddPackFindersEvent event, String modid, String name) {
        event.addPackFinders(Ostentum.id("resourcepacks/" + modid), net.minecraft.server.packs.PackType.CLIENT_RESOURCES,
            net.minecraft.network.chat.Component.literal("Ostentum: " + name),
            net.minecraft.server.packs.repository.PackSource.BUILT_IN, true, net.minecraft.server.packs.repository.Pack.Position.TOP);
    }

    static void init() {
        if (WILLOW_WHIP != null) {
            OstentumWhips.register("willow_whip", willow());
        }
        if (WISTERIA_WHIP != null) {
            OstentumWhips.register("wisteria_whip", wisteria());
        }
    }

    /**
     * Willow: the Vine Whip's reach and weight on a slender willow switch. A tip hit stings like a willow switch does:
     * the target is weakened (Weakness I, 3 s), so it hits back softer.
     */
    static WhipDefinition willow() {
        return WhipDefinition.builder(Ostentum.id("willow_whip"))
            .tuning(t -> t.length(4.5).damage(5).knockback(0))
            .coiled().texture(OstentumWhips.lash("willow_whip")).width(0.1F, 0.04F)
            .summonTag(new WhipDefinition.SummonTag(240, 2, 1.0, 0.0))
            .sounds(SoundEvents.PLAYER_ATTACK_SWEEP, SoundEvents.VINE_STEP)
            .crackParticle(ParticleTypes.COMPOSTER)
            .hooks(new WhipHooks() {
                @Override
                public void landed(WhipHit hit, boolean hurt) {
                    LivingEntity target = hit.living();
                    if (hurt && hit.tip && target != null) {
                        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), hit.player);
                    }
                }
            })
            .build();
    }

    /**
     * Wisteria: the Vine Whip's reach and weight split into three blossoming cords fanned wide, each able to strike its
     * own target. client.WisteriaStyle draws one cord in each of the wisteria's colours.
     */
    static WhipDefinition wisteria() {
        return WhipDefinition.builder(Ostentum.id("wisteria_whip"))
            .tuning(t -> t.length(4.5).damage(5).knockback(0).strands(3).strandSpread(8).maxTargets(3))
            .coiled().texture(OstentumWhips.lash("wisteria_whip")).width(0.1F, 0.04F)
            .summonTag(new WhipDefinition.SummonTag(240, 2, 1.0, 0.0))
            .sounds(SoundEvents.PLAYER_ATTACK_SWEEP, SoundEvents.AZALEA_LEAVES_STEP)
            .crackParticle(ParticleTypes.CHERRY_LEAVES)
            .build();
    }

    private CompatWhips() {}
}
