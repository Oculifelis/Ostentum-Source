package com.ostentum;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Elytra looks (1.21.1): a smithing recipe (data/ostentum/recipe/*_elytra_smithing.json) sets {@code ostentum:elytra_look}
 * on an elytra. The stack stays a vanilla elytra; the client draws the wings from
 * {@code <namespace>:textures/entity/elytra_look/<path>.png} and the icon from the model
 * {@code <namespace>:item/elytra_look/<path>}, so a pack adds a look with a recipe, two textures, a model and a lang line.
 */
public final class ElytraLooks {
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Ostentum.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> LOOK = COMPONENTS.register("elytra_look",
        () -> DataComponentType.<ResourceLocation>builder().persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC).build());

    private ElytraLooks() {}

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    /** The look on an elytra, or null. */
    public static ResourceLocation look(ItemStack stack) {
        return stack.is(Items.ELYTRA) ? stack.get(LOOK.get()) : null;
    }

    /** The worn wings texture of the stack's look, or null for none. */
    public static ResourceLocation wornTexture(ItemStack stack) {
        ResourceLocation look = look(stack);
        return look == null ? null : ResourceLocation.fromNamespaceAndPath(look.getNamespace(), "textures/entity/elytra_look/" + look.getPath() + ".png");
    }

    /** Broken wings keep vanilla's broken elytra icon: no look has broken art. */
    public static boolean broken(ItemStack stack) {
        return !ElytraItem.isFlyEnabled(stack);
    }

    public static String langKey(ResourceLocation look) {
        return "item." + look.getNamespace() + ".elytra_look." + look.getPath();
    }
}
