package com.ostentum.client;

import com.ostentum.ElytraLooks;
import com.ostentum.Ostentum;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Elytra look icons and tooltip (1.20.1). Every model under {@code models/item/elytra_look/} is baked; the vanilla
 * elytra's item model then shows the model of the stack's look while the wings still fly, and vanilla's own models
 * (broken included) otherwise.
 */
@Mod.EventBusSubscriber(modid = Ostentum.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ElytraLookClient {
    private static final String FOLDER = "models/item/elytra_look";
    private static final String PREFIX = "item/elytra_look/";

    private ElytraLookClient() {}

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        Minecraft.getInstance().getResourceManager().listResources(FOLDER, path -> path.getPath().endsWith(".json")).keySet().forEach(file -> {
            String name = file.getPath().substring(FOLDER.length() + 1, file.getPath().length() - ".json".length());
            event.register(new ResourceLocation(file.getNamespace(), PREFIX + name));
        });
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        Map<ResourceLocation, BakedModel> models = event.getModels();
        ModelResourceLocation elytra = new ModelResourceLocation(new ResourceLocation("minecraft", "elytra"), "inventory");
        BakedModel original = models.get(elytra);
        if (original == null) {
            return;
        }
        Map<ResourceLocation, BakedModel> looks = new HashMap<>();
        models.forEach((key, model) -> {
            if (!(key instanceof ModelResourceLocation) && key.getPath().startsWith(PREFIX)) {
                looks.put(new ResourceLocation(key.getNamespace(), key.getPath().substring(PREFIX.length())), model);
            }
        });
        ItemOverrides vanilla = original.getOverrides();
        ItemOverrides withLooks = new ItemOverrides() {
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                ResourceLocation look = ElytraLooks.look(stack);
                if (look != null && !ElytraLooks.broken(stack)) {
                    BakedModel shown = looks.get(look);
                    if (shown != null) {
                        return shown;
                    }
                }
                return vanilla.resolve(model, stack, level, entity, seed);
            }
        };
        models.put(elytra, new BakedModelWrapper<>(original) {
            @Override
            public ItemOverrides getOverrides() {
                return withLooks;
            }
        });
    }

    /** The look's name under the item name. */
    @Mod.EventBusSubscriber(modid = Ostentum.MODID, value = Dist.CLIENT)
    public static final class Tooltip {
        private Tooltip() {}

        @SubscribeEvent
        public static void tooltip(ItemTooltipEvent event) {
            ResourceLocation look = ElytraLooks.look(event.getItemStack());
            if (look != null && I18n.exists(ElytraLooks.langKey(look))) {
                var lines = event.getToolTip();
                lines.add(Math.min(1, lines.size()), Component.translatable(ElytraLooks.langKey(look)).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
