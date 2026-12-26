package com.ostentum.weapon;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Checks that the gauntlets and bolts are 3D on the hand: each item's in-hand model exists, has elements, carries
 * first and third person hand transforms and a texture that is in the jar, while the inventory, ground and item frame
 * still show the flat sprite, and Copper Gauntlets named PatinaName.NAME swap to the verdigris hand model. Read
 * straight from the jar, so it runs on a dedicated server. Run from WeaponTest.
 */
final class HandModelsTest {
    private HandModelsTest() {}

    private static final List<String> WORN = List.of("breeze_gauntlets", "golem_fists", "studded_leather_gloves",
        "slime_gauntlets", "copper_gauntlets", "amethyst_gauntlets");
    private static final List<String> HELD = List.of("rope_bolt", "spark_bolt", "frost_bolt");

    static void run(BiConsumer<String, Boolean> check) {
        for (String id : WORN) {
            item(id, id + "_worn", check);
        }
        for (String id : HELD) {
            item(id, id + "_held", check);
        }
        patina(check);
    }

    /** Copper gauntlets named PatinaName.NAME swap to the verdigris hand model; everywhere else the bright copper. */
    private static void patina(BiConsumer<String, Boolean> check) {
        String id = "copper_gauntlets";
        check.accept(id + ": the patina look has its own 3D in-hand model and texture", handModel(id + "_worn_patina"));
        boolean swaps;
        JsonObject def = json("items/" + id + ".json");
        if (def != null) {
            JsonObject hand = def.getAsJsonObject("model").getAsJsonObject("fallback");
            swaps = "minecraft:condition".equals(hand.get("type").getAsString())
                && "ostentum:patina_name".equals(hand.get("property").getAsString())
                && hand.getAsJsonObject("on_true").get("model").getAsString().equals("ostentum:item/" + id + "_worn_patina")
                && hand.getAsJsonObject("on_false").get("model").getAsString().equals("ostentum:item/" + id + "_worn");
        } else {
            JsonObject m = json("models/item/" + id + ".json");
            JsonObject o = m == null || !m.has("overrides") ? null : m.getAsJsonArray("overrides").get(0).getAsJsonObject();
            JsonObject alt = json("models/item/" + id + "_patina.json");
            swaps = o != null && o.getAsJsonObject("predicate").has("ostentum:patina")
                && o.get("model").getAsString().equals("ostentum:item/" + id + "_patina")
                && alt != null && alt.getAsJsonObject("base").get("parent").getAsString().equals("ostentum:item/" + id + "_worn_patina")
                && parent(alt.getAsJsonObject("perspectives"), "gui").equals("ostentum:item/" + id + "_icon");
        }
        check.accept("copper gauntlets: the patina name picks the verdigris hand model, the icon stays flat", swaps);
        check.accept("copper gauntlets: the patina name matches ignoring case and spaces, nothing else does",
            PatinaName.matches(named("  pATINA IN ANVIL ")) && PatinaName.matches(named(PatinaName.NAME))
                && !PatinaName.matches(named("Patina")) && !PatinaName.matches(named("Patina in anvils"))
                && !PatinaName.matches(new ItemStack(OstentumGauntlets.COPPER.get())));
    }

    private static ItemStack named(String name) {
        ItemStack stack = new ItemStack(OstentumGauntlets.COPPER.get());
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static void item(String id, String hand, BiConsumer<String, Boolean> check) {
        check.accept(id + ": 3D in-hand model with hand transforms and its own texture", handModel(hand));
        check.accept(id + ": inventory, ground and frame keep the flat sprite, hands get the 3D model", routes(id, hand));
    }

    private static boolean handModel(String hand) {
        JsonObject model = json("models/item/" + hand + ".json");
        boolean solid = model != null && model.has("elements") && model.getAsJsonArray("elements").size() >= 5;
        // every box needs at least one face, or the client refuses the whole model
        if (solid) {
            for (var element : model.getAsJsonArray("elements")) {
                JsonObject faces = element.getAsJsonObject().getAsJsonObject("faces");
                solid &= faces != null && faces.size() > 0;
            }
        }
        boolean posed = model != null && model.has("display")
            && model.getAsJsonObject("display").has("thirdperson_righthand")
            && model.getAsJsonObject("display").has("firstperson_righthand");
        boolean painted = model != null && exists("textures/" + path(model.getAsJsonObject("textures").get("t").getAsString()) + ".png");
        return solid && posed && painted && !model.has("parent");
    }

    /** 26.x: the item definition selects on display context; 1.20.1 / 1.21.1: a separate_transforms item model. */
    private static boolean routes(String id, String hand) {
        JsonObject def = json("items/" + id + ".json");
        if (def != null) {
            JsonObject m = def.getAsJsonObject("model");
            if (!"minecraft:select".equals(m.get("type").getAsString())) {
                return false;
            }
            JsonObject flat = m.getAsJsonArray("cases").get(0).getAsJsonObject();
            JsonArray when = flat.getAsJsonArray("when");
            return when.toString().contains("\"gui\"") && when.toString().contains("\"ground\"") && when.toString().contains("\"fixed\"")
                && flat.getAsJsonObject("model").get("model").getAsString().equals("ostentum:item/" + id)
                && hand(m.getAsJsonObject("fallback")).equals("ostentum:item/" + hand)
                && flatSprite(id);
        }
        JsonObject m = json("models/item/" + id + ".json");
        if (m == null || !m.has("base") || !m.has("perspectives")) {
            return false;
        }
        JsonObject p = m.getAsJsonObject("perspectives");
        String icon = "ostentum:item/" + id + "_icon";
        return m.getAsJsonObject("base").get("parent").getAsString().equals("ostentum:item/" + hand)
            && parent(p, "gui").equals(icon) && parent(p, "ground").equals(icon) && parent(p, "fixed").equals(icon)
            && flatSprite(id + "_icon");
    }

    /** The in-hand branch: a plain model, or the bright side of the copper gauntlets' patina condition. */
    private static String hand(JsonObject fallback) {
        JsonObject m = fallback.has("on_false") ? fallback.getAsJsonObject("on_false") : fallback;
        return m.get("model").getAsString();
    }

    private static boolean flatSprite(String model) {
        JsonObject m = json("models/item/" + model + ".json");
        return m != null && m.has("textures") && m.getAsJsonObject("textures").has("layer0")
            && exists("textures/" + path(m.getAsJsonObject("textures").get("layer0").getAsString()) + ".png");
    }

    private static String parent(JsonObject perspectives, String key) {
        JsonElement e = perspectives.get(key);
        return e == null ? "" : e.getAsJsonObject().get("parent").getAsString();
    }

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    private static boolean exists(String path) {
        return HandModelsTest.class.getResource("/assets/ostentum/" + path) != null;
    }

    private static JsonObject json(String path) {
        try (InputStream in = HandModelsTest.class.getResourceAsStream("/assets/ostentum/" + path)) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }
}
