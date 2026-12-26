package com.ostentum;

import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Elytra looks (1.20.1): the {@code ostentum:elytra_look_smithing} recipe (data/ostentum/recipes/*_elytra_smithing.json)
 * is a smithing transform that keeps the base's tag and writes its {@code look} into {@link #TAG}. The stack stays a
 * vanilla elytra; the client draws the wings from {@code <namespace>:textures/entity/elytra_look/<path>.png} and the
 * icon from the model {@code <namespace>:item/elytra_look/<path>}, so a pack adds a look with a recipe, two textures, a
 * model and a lang line.
 */
public final class ElytraLooks {
    public static final String TAG = "OstentumElytraLook";

    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Ostentum.MODID);
    public static final RegistryObject<RecipeSerializer<Recipe>> SMITHING = SERIALIZERS.register("elytra_look_smithing", Serializer::new);

    private ElytraLooks() {}

    public static void init(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }

    /** The look on an elytra, or null. */
    public static ResourceLocation look(ItemStack stack) {
        if (!stack.is(Items.ELYTRA) || stack.getTag() == null || !stack.getTag().contains(TAG, 8)) {
            return null;
        }
        return ResourceLocation.tryParse(stack.getTag().getString(TAG));
    }

    /** The worn wings texture of the stack's look, or null for none. */
    public static ResourceLocation wornTexture(ItemStack stack) {
        ResourceLocation look = look(stack);
        return look == null ? null : new ResourceLocation(look.getNamespace(), "textures/entity/elytra_look/" + look.getPath() + ".png");
    }

    /** Broken wings keep vanilla's broken elytra icon: no look has broken art. */
    public static boolean broken(ItemStack stack) {
        return !ElytraItem.isFlyEnabled(stack);
    }

    public static String langKey(ResourceLocation look) {
        return "item." + look.getNamespace() + ".elytra_look." + look.getPath();
    }

    /** A smithing transform that also sets the look; the base's tag (damage, enchantments, name) is kept. */
    public static final class Recipe extends SmithingTransformRecipe {
        private final Ingredient template;
        private final Ingredient base;
        private final Ingredient addition;
        private final ItemStack result;
        private final ResourceLocation look;

        public Recipe(ResourceLocation id, Ingredient template, Ingredient base, Ingredient addition, ItemStack result, ResourceLocation look) {
            super(id, template, base, addition, result);
            this.template = template;
            this.base = base;
            this.addition = addition;
            this.result = result;
            this.look = look;
        }

        @Override
        public ItemStack assemble(Container container, RegistryAccess access) {
            return withLook(super.assemble(container, access));
        }

        @Override
        public ItemStack getResultItem(RegistryAccess access) {
            return withLook(this.result.copy());
        }

        private ItemStack withLook(ItemStack stack) {
            stack.getOrCreateTag().putString(TAG, this.look.toString());
            return stack;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return SMITHING.get();
        }
    }

    private static final class Serializer implements RecipeSerializer<Recipe> {
        @Override
        public Recipe fromJson(ResourceLocation id, JsonObject json) {
            return new Recipe(id, Ingredient.fromJson(GsonHelper.getNonNull(json, "template")), Ingredient.fromJson(GsonHelper.getNonNull(json, "base")),
                Ingredient.fromJson(GsonHelper.getNonNull(json, "addition")), ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result")),
                new ResourceLocation(GsonHelper.getAsString(json, "look")));
        }

        @Override
        public Recipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new Recipe(id, Ingredient.fromNetwork(buf), Ingredient.fromNetwork(buf), Ingredient.fromNetwork(buf), buf.readItem(), buf.readResourceLocation());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, Recipe recipe) {
            recipe.template.toNetwork(buf);
            recipe.base.toNetwork(buf);
            recipe.addition.toNetwork(buf);
            buf.writeItem(recipe.result);
            buf.writeResourceLocation(recipe.look);
        }
    }
}
