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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Elytra look icons and tooltip (1.21.1). Every model under {@code models/item/elytra_look/} is baked; the vanilla
 * elytra's item model then shows the model of the stack's look while the wings still fly, and vanilla's own models
 * (broken included) otherwise.
 */
@EventBusSubscriber(modid = Ostentum.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ElytraLookClient {
    private static final String FOLDER = "models/item/elytra_look";

    private ElytraLookClient() {}

    static ModelResourceLocation model(ResourceLocation look) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(look.getNamespace(), "item/elytra_look/" + look.getPath()));
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        Minecraft.getInstance().getResourceManager().listResources(FOLDER, path -> path.getPath().endsWith(".json")).keySet().forEach(file -> {
            String name = file.getPath().substring(FOLDER.length() + 1, file.getPath().length() - ".json".length());
            event.register(model(ResourceLocation.fromNamespaceAndPath(file.getNamespace(), name)));
        });
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        ModelResourceLocation elytra = ModelResourceLocation.inventory(ResourceLocation.withDefaultNamespace("elytra"));
        BakedModel original = models.get(elytra);
        if (original == null) {
            return;
        }
        Map<ResourceLocation, BakedModel> looks = new HashMap<>();
        models.forEach((key, model) -> {
            String path = key.id().getPath();
            if (key.variant().equals(ModelResourceLocation.STANDALONE_VARIANT) && path.startsWith("item/elytra_look/")) {
                looks.put(ResourceLocation.fromNamespaceAndPath(key.id().getNamespace(), path.substring("item/elytra_look/".length())), model);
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
    @EventBusSubscriber(modid = Ostentum.MODID, value = Dist.CLIENT)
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
