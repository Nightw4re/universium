package com.universium.astraporta.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;

/**
 * What a player can get in a world with Astra Porta and Astra Fabrica alone: what the game has, what the sources of
 * Fabrica in the world drop, what the chests of the ruins hold and everything recipes make out of that, in machines
 * too, once the machine and the technology card for it can be had.
 */
final class Obtainable {
    /** The machine a type of recipe is made in. */
    private static final Map<String, String> STATIONS = Map.of("astrafabrica:pressing", "astrafabrica:alloy_press",
            "astrafabrica:processing", "astrafabrica:fluid_processor",
            "astrafabrica:fabricating", "astrafabrica:molecular_fabricator");
    private final MinecraftServer server;
    private final Set<String> items = new HashSet<>();
    /** The technologies whose card can be had; D also comes out of the scanner with a spyglass. */
    private final Set<String> cards = new HashSet<>();
    private final Set<String> fluids = new HashSet<>(List.of("minecraft:water", "minecraft:lava"));

    private Obtainable(MinecraftServer server) {
        this.server = server;
    }

    static Set<String> items(MinecraftServer server) {
        Obtainable all = new Obtainable(server);
        all.world();
        all.recipes();
        return all.items;
    }

    private Map<Identifier, Resource> files(String folder) {
        return server.getResourceManager().listResources(folder, id -> id.getPath().endsWith(".json"));
    }

    private static JsonObject read(Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Every string value, at any depth; under a key of this name when one is given. */
    private static void strings(JsonElement element, String key, List<String> found) {
        if (element instanceof JsonObject object) {
            object.entrySet().forEach(entry -> {
                if (entry.getValue().isJsonPrimitive()) {
                    if (key == null || entry.getKey().equals(key)) {
                        found.add(entry.getValue().getAsString());
                    }
                } else {
                    strings(entry.getValue(), key, found);
                }
            });
        } else if (element instanceof JsonArray array) {
            array.forEach(one -> {
                // A bare string of a list, such as the growth stages of a feature, only where any string counts.
                if (key == null && one.isJsonPrimitive()) {
                    found.add(one.getAsString());
                } else {
                    strings(one, key, found);
                }
            });
        }
    }

    private void world() {
        BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals("minecraft"))
                .forEach(id -> items.add(id.toString()));
        Map<Identifier, Resource> loot = files("loot_table");
        // A source counts only when some biomes are given it.
        List<String> placed = new ArrayList<>();
        files("neoforge/biome_modifier").values()
                .forEach(resource -> strings(read(resource), "features", placed));
        files("worldgen/feature").forEach((file, resource) -> {
            String feature = file.getNamespace() + ":" + file.getPath()
                    .substring("worldgen/feature/".length(), file.getPath().length() - ".json".length());
            if (file.getNamespace().equals("astrafabrica") && placed.contains(feature)) {
                List<String> blocks = new ArrayList<>();
                strings(read(resource), null, blocks);
                blocks.removeIf(name -> !name.startsWith("astrafabrica:"));
                for (String block : blocks) {
                    Identifier id = Identifier.parse(block);
                    Resource table = loot.get(Identifier.fromNamespaceAndPath(id.getNamespace(),
                            "loot_table/blocks/" + id.getPath() + ".json"));
                    if (table != null) {
                        List<String> drops = new ArrayList<>();
                        strings(read(table), "name", drops);
                        items.addAll(drops);
                    }
                }
            }
        });
        loot.forEach((file, resource) -> {
            if (file.getNamespace().equals("astraporta") && file.getPath().startsWith("loot_table/chests/")) {
                List<String> drops = new ArrayList<>();
                strings(read(resource), "name", drops);
                items.addAll(drops);
            }
        });
    }

    private void recipes() {
        List<JsonObject> recipes = files("recipe").values().stream().map(Obtainable::read).toList();
        boolean grown = true;
        while (grown) {
            grown = false;
            if (items.contains("astrafabrica:data_scanner") && items.contains("astrafabrica:blank_data_card")) {
                grown |= cards.add("astrafabrica:d");
            }
            for (JsonObject recipe : recipes) {
                if (recipe.has("cards")) {
                    grown |= research(recipe);
                } else if (possible(recipe)) {
                    grown |= take(recipe);
                }
            }
        }
    }

    private boolean take(JsonObject recipe) {
        List<String> results = new ArrayList<>();
        for (String key : List.of("result", "results")) {
            if (recipe.has(key)) {
                JsonElement result = recipe.get(key);
                if (result.isJsonPrimitive()) {
                    results.add(result.getAsString());
                } else {
                    strings(result, "id", results);
                }
            }
        }
        boolean grown = items.addAll(results);
        if (recipe.has("fluid_result")) {
            grown |= fluids.add(recipe.getAsJsonObject("fluid_result").get("fluid").getAsString());
        }
        return grown;
    }

    /** A field of research gives its cards where the laboratory, a blank card and all it takes can be had. */
    private boolean research(JsonObject field) {
        if (!items.containsAll(List.of("astrafabrica:research_laboratory", "astrafabrica:blank_data_card",
                "astrafabrica:lab_sample"))) {
            return false;
        }
        if (field.has("samples") && !StreamSupport.stream(field.getAsJsonArray("samples").spliterator(), false)
                .allMatch(one -> has(one.getAsJsonObject().get("item")))) {
            return false;
        }
        if (field.has("fluid") && !hasFluid(field.getAsJsonObject("fluid").get("fluid").getAsString())) {
            return false;
        }
        boolean grown = false;
        for (JsonElement card : field.getAsJsonArray("cards")) {
            grown |= cards.add(card.getAsJsonObject().get("technology").getAsString());
        }
        return grown;
    }

    private boolean possible(JsonObject recipe) {
        String station = STATIONS.get(recipe.get("type").getAsString());
        if (station != null && !items.contains(station)) {
            return false;
        }
        if (recipe.has("card") && !cards.contains(recipe.get("card").getAsString())) {
            return false;
        }
        if (recipe.has("fluids") && !StreamSupport.stream(recipe.getAsJsonArray("fluids").spliterator(), false)
                .allMatch(one -> hasFluid(one.getAsJsonObject().get("fluid").getAsString()))) {
            return false;
        }
        List<JsonElement> needed = new ArrayList<>();
        if (recipe.has("key")) {
            recipe.getAsJsonObject("key").entrySet().forEach(entry -> needed.add(entry.getValue()));
        }
        if (recipe.has("ingredients")) {
            recipe.getAsJsonArray("ingredients").forEach(needed::add);
        }
        if (recipe.has("items")) {
            recipe.getAsJsonArray("items").forEach(one -> needed.add(one.getAsJsonObject().get("item")));
        }
        for (String key : List.of("ingredient", "input", "base", "addition", "template")) {
            if (recipe.has(key)) {
                needed.add(recipe.get(key));
            }
        }
        // A recipe whose parts are not read here proves nothing.
        return !needed.isEmpty() && needed.stream().allMatch(this::has);
    }

    /** A fluid or a tag of fluids, of which any one will do. */
    private boolean hasFluid(String name) {
        if (!name.startsWith("#")) {
            return fluids.contains(name);
        }
        var tag = TagKey.create(Registries.FLUID, Identifier.parse(name.substring(1)));
        return StreamSupport.stream(BuiltInRegistries.FLUID.getTagOrEmpty(tag).spliterator(), false)
                .anyMatch(fluid -> fluids.contains(BuiltInRegistries.FLUID.getKey(fluid.value()).toString()));
    }

    /** An ingredient: an item, a tag or a list of which any one will do. */
    private boolean has(JsonElement ingredient) {
        if (ingredient instanceof JsonArray any) {
            return StreamSupport.stream(any.spliterator(), false).anyMatch(this::has);
        }
        if (!ingredient.isJsonPrimitive()) {
            return false;
        }
        String name = ingredient.getAsString();
        if (!name.startsWith("#")) {
            return items.contains(name);
        }
        var tag = TagKey.create(Registries.ITEM, Identifier.parse(name.substring(1)));
        return StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(tag).spliterator(), false)
                .anyMatch(item -> items.contains(BuiltInRegistries.ITEM.getKey(item.value()).toString()));
    }
}
