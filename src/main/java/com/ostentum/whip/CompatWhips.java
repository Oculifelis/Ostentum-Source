package com.ostentum.whip;

import com.fundamentum.whip.WhipDefinition;
import com.fundamentum.whip.WhipHit;
import com.fundamentum.whip.WhipHooks;
import com.ostentum.Ostentum;
import com.ostentum.Props;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.RegistryObject;

/**
 * Whips that exist only beside another mod (1.9.10): with Biomes O' Plenty the Willow Whip. (The Wisteria Whip is not
 * on 1.20.1: Regions Unexplored 0.5 for 1.20.1 has no wisteria; see PORTING.md.) Without that mod the item is never registered, so it has no tab entry, recipe (each recipe carries a
 * mod_loaded condition), tag entry (required: false) or guide entry (a mod flag).
 */
public final class CompatWhips {
    public static final String BOP = "biomesoplenty";

    public static final RegistryObject<Item> WILLOW_WHIP = loaded(BOP)
        ? Props.simple(Ostentum.ITEMS, "willow_whip", p -> p.stacksTo(1).enchantable(12)) : null;

    public static boolean loaded(String modid) {
        return ModList.get().isLoaded(modid);
    }

    /**
     * The Willow Whip's guide page lives in resourcepacks/biomesoplenty (written by tools/fundamentum_guide.py). That
     * folder is offered as an always-on built-in resource pack only while the whip is registered, so the guide never
     * lists a whip that is not in the game.
     */
    public static void packs(net.minecraftforge.event.AddPackFindersEvent event) {
        if (event.getPackType() != net.minecraft.server.packs.PackType.CLIENT_RESOURCES || WILLOW_WHIP == null) return;
        java.nio.file.Path dir = ModList.get().getModFileById(Ostentum.MODID).getFile().findResource("resourcepacks/" + BOP);
        event.addRepositorySource(accept -> {
            net.minecraft.server.packs.repository.Pack pack = net.minecraft.server.packs.repository.Pack.readMetaAndCreate(
                "ostentum:resourcepacks/" + BOP, net.minecraft.network.chat.Component.literal("Ostentum: Biomes O' Plenty"), true,
                id -> new net.minecraft.server.packs.PathPackResources(id, dir, true),
                net.minecraft.server.packs.PackType.CLIENT_RESOURCES, net.minecraft.server.packs.repository.Pack.Position.TOP,
                net.minecraft.server.packs.repository.PackSource.BUILT_IN);
            if (pack != null) accept.accept(pack);
        });
    }

    static void init() {
        if (WILLOW_WHIP != null) {
            OstentumWhips.register("willow_whip", willow());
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

    private CompatWhips() {}
}
