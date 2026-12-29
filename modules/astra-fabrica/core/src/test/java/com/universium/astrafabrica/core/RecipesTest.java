package com.universium.astrafabrica.core;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The crafting recipes: the ones the assignment gives are as it gives them, and nothing needs what cannot be had. */
class RecipesTest {
    @Test
    void everyEquipmentAssetHasItsTexture() throws Exception {
        Path assets = Path.of("../common/src/main/resources/assets/astrafabrica");
        try (var files = Files.list(assets.resolve("equipment"))) {
            var all = files.toList();
            assertFalse(all.isEmpty());
            for (Path file : all) {
                var matcher = java.util.regex.Pattern.compile("\"texture\"\\s*:\\s*\"astrafabrica:([a-z0-9_/]+)\"")
                        .matcher(Files.readString(file));
                assertTrue(matcher.find(), file.toString());
                Path texture = assets.resolve("textures/entity/equipment/humanoid/" + matcher.group(1) + ".png");
                assertTrue(Files.exists(texture), texture.toString());
            }
        }
    }

    private static final Path RECIPES = Path.of("").toAbsolutePath().getParent()
            .resolve("common/src/main/resources/data/astrafabrica/recipe");

    private record Recipe(int count, Map<String, Integer> inputs) {
    }

    /** Assignment 0.2 (docs/zadani-0.2/recepty.json), in the ids of this mod. Where it asks for a source or a fluid that does
     * not exist yet, a thing of the game stands in. */
    /** What is mined or picked up: the two metals and the sources of the assignment. */
    private static final Set<String> FOUND = Set.of("astrafabrica:raw_ferrite", "astrafabrica:raw_trinium",
            "astrafabrica:halite", "astrafabrica:prism_quartz", "astrafabrica:silica_sand", "astrafabrica:cryonite", "astrafabrica:resin_glob", "astrafabrica:pyrite_flux", "astrafabrica:pressure_pearl", "astrafabrica:memory_shard", "astrafabrica:dense_galena", "astrafabrica:raw_asterium", "astrafabrica:resonium", "astrafabrica:nyx_glass", "astrafabrica:voltaic_crystal", "astrafabrica:comet_ice", "astrafabrica:iridium_nodule");

    private static final Map<String, Recipe> GIVEN = Map.ofEntries(
            Map.entry("conductive_wire", new Recipe(4, Map.of("minecraft:copper_ingot", 2, "minecraft:redstone", 1))),
            Map.entry("structural_plate", new Recipe(2, Map.of("minecraft:iron_ingot", 3, "minecraft:copper_ingot", 1))),
            Map.entry("control_chip", new Recipe(2, Map.of("astrafabrica:conductive_wire", 2, "minecraft:redstone", 1,
                    "minecraft:quartz", 1, "minecraft:glass", 1))),
            Map.entry("machine_casing", new Recipe(1, Map.of("astrafabrica:structural_plate", 4, "minecraft:glass", 1,
                    "minecraft:redstone", 1))),
            Map.entry("copper_coil", new Recipe(2, Map.of("astrafabrica:conductive_wire", 4, "minecraft:iron_ingot", 1))),
            Map.entry("power_cell", new Recipe(1, Map.of("astrafabrica:copper_coil", 1, "minecraft:gold_ingot", 1,
                    "minecraft:redstone", 2))),
            Map.entry("energy_interface", new Recipe(1, Map.of("astrafabrica:machine_casing", 1, "astrafabrica:copper_coil", 2,
                    "astrafabrica:control_chip", 1))),
            Map.entry("blank_data_card", new Recipe(2, Map.of("astrafabrica:control_chip", 1, "minecraft:paper", 1, "minecraft:gold_ingot", 1))),
            Map.entry("ferrite_ingot", new Recipe(2, Map.of("astrafabrica:raw_ferrite", 1, "minecraft:iron_ingot", 1))),
            Map.entry("field_lens", new Recipe(2, Map.of("astrafabrica:silica_sand", 2, "minecraft:glass", 1))),
            Map.entry("prism_chip", new Recipe(2, Map.of("astrafabrica:prism_quartz", 1, "astrafabrica:control_chip", 1))),
            Map.entry("reinforced_frame", new Recipe(1, Map.of("astrafabrica:structural_plate", 2, "astrafabrica:ferrite_ingot", 2, "minecraft:obsidian", 1))),
            Map.entry("trinium_ingot", new Recipe(1, Map.of("astrafabrica:raw_trinium", 1, "astrafabrica:ferrite_ingot", 1))),
            Map.entry("trinium_plate", new Recipe(2, Map.of("astrafabrica:trinium_ingot", 2, "astrafabrica:structural_plate", 1))),
            Map.entry("sealed_gasket", new Recipe(4, Map.of("astrafabrica:resin_glob", 1, "minecraft:leather", 1))),
            Map.entry("pressure_vessel", new Recipe(2, Map.of("astrafabrica:trinium_plate", 2, "minecraft:glass", 1, "astrafabrica:sealed_gasket", 1))),
            Map.entry("memory_matrix", new Recipe(2, Map.of("astrafabrica:memory_shard", 2, "astrafabrica:prism_chip", 1, "astrafabrica:blank_data_card", 1))),
            Map.entry("navigation_processor", new Recipe(1, Map.of("astrafabrica:memory_matrix", 2, "astrafabrica:prism_chip", 1, "astrafabrica:field_lens", 1))),
            Map.entry("field_coil", new Recipe(2, Map.of("astrafabrica:copper_coil", 1, "astrafabrica:trinium_plate", 1, "astrafabrica:dielectric_resin", 250))),
            Map.entry("oxygen_membrane", new Recipe(2, Map.of("astrafabrica:pressure_pearl", 1, "astrafabrica:sealed_gasket", 1, "astrafabrica:dielectric_resin", 250))),
            Map.entry("servo_motor", new Recipe(4, Map.of("astrafabrica:ferrite_ingot", 2, "astrafabrica:copper_coil", 1, "astrafabrica:control_chip", 1))),
            Map.entry("crystal_oscillator", new Recipe(2, Map.of("astrafabrica:prism_chip", 1, "astrafabrica:prism_quartz", 1, "minecraft:amethyst_shard", 1))),
            Map.entry("oxygen_generator", new Recipe(1, Map.of("astrafabrica:reinforced_frame", 1, "astrafabrica:oxygen_membrane", 2, "astrafabrica:pressure_vessel", 1, "astrafabrica:copper_coil", 2))),
            Map.entry("containment_shield", new Recipe(1, Map.of("astrafabrica:reinforced_frame", 2, "astrafabrica:field_coil", 2, "astrafabrica:oxygen_membrane", 1, "astrafabrica:power_cell", 1))),
            Map.entry("thermal_dynamo", new Recipe(1, Map.of("astrafabrica:machine_casing", 1, "astrafabrica:copper_coil", 1,
                    "astrafabrica:power_cell", 1, "minecraft:blaze_powder", 1))),
            Map.entry("alloy_press", new Recipe(1, Map.of("astrafabrica:machine_casing", 2, "astrafabrica:copper_coil", 2,
                    "astrafabrica:power_cell", 1, "minecraft:diamond", 1))),
            Map.entry("fluid_processor", new Recipe(1, Map.of("astrafabrica:machine_casing", 1, "astrafabrica:copper_coil", 1,
                    "minecraft:glass", 2, "astrafabrica:control_chip", 1))),
            Map.entry("fluid_reservoir", new Recipe(1, Map.of("minecraft:glass", 4, "astrafabrica:structural_plate", 2))),
            Map.entry("asterium_ingot", new Recipe(2, Map.of("astrafabrica:raw_asterium", 2, "astrafabrica:trinium_ingot", 1,
                    "astrafabrica:thermal_flux", 250))),
            Map.entry("thermal_cell", new Recipe(1, Map.of("astrafabrica:power_cell", 1, "minecraft:blaze_powder", 1, "astrafabrica:ferrite_ingot", 1))),
            Map.entry("shielding_plate", new Recipe(2, Map.of("astrafabrica:dense_galena", 1, "astrafabrica:trinium_plate", 1))),
            Map.entry("spatial_plate", new Recipe(2, Map.of("astrafabrica:asterium_ingot", 2, "astrafabrica:trinium_plate", 1, "astrafabrica:cryogel", 250))),
            Map.entry("resonance_matrix", new Recipe(2, Map.of("astrafabrica:resonium", 1, "astrafabrica:prism_chip", 1, "minecraft:ender_pearl", 1, "astrafabrica:resonant_fluid", 250))),
            Map.entry("power_relay", new Recipe(2, Map.of("astrafabrica:power_cell", 1, "astrafabrica:ferrite_ingot", 1, "astrafabrica:copper_coil", 1))),
            Map.entry("ion_nozzle", new Recipe(2, Map.of("astrafabrica:trinium_plate", 2, "astrafabrica:pyrite_flux", 1, "astrafabrica:thermal_flux", 250))),
            Map.entry("targeting_lens", new Recipe(2, Map.of("astrafabrica:nyx_glass", 1, "astrafabrica:field_lens", 1, "astrafabrica:prism_chip", 1))),
            Map.entry("storm_capacitor", new Recipe(2, Map.of("astrafabrica:voltaic_crystal", 1, "astrafabrica:power_cell", 1, "astrafabrica:cryogel", 250))),
            Map.entry("comet_cell", new Recipe(2, Map.of("astrafabrica:comet_ice", 1, "astrafabrica:pressure_vessel", 1, "astrafabrica:cryogel", 500))),
            Map.entry("iridium_contact", new Recipe(4, Map.of("astrafabrica:iridium_nodule", 1, "astrafabrica:ferrite_ingot", 1))),
            Map.entry("reactor_bus", new Recipe(4, Map.of("astrafabrica:voltaic_crystal", 1, "astrafabrica:field_coil", 1, "astrafabrica:power_relay", 1))),
            Map.entry("survey_beacon", new Recipe(2, Map.of("astrafabrica:field_lens", 1, "astrafabrica:prism_chip", 1, "astrafabrica:power_cell", 1, "minecraft:ender_pearl", 1))),
            Map.entry("reactor_heart", new Recipe(1, Map.of("astrafabrica:storm_capacitor", 4, "astrafabrica:reactor_bus", 2, "astrafabrica:containment_ring", 1, "minecraft:nether_star", 1))),
            Map.entry("orbital_cpu", new Recipe(2, Map.of("astrafabrica:navigation_processor", 2, "astrafabrica:iridium_contact", 2, "astrafabrica:memory_matrix", 1))),
            Map.entry("precision_actuator", new Recipe(2, Map.of("astrafabrica:servo_motor", 2, "astrafabrica:memory_matrix", 1, "astrafabrica:trinium_plate", 1))),
            Map.entry("containment_ring", new Recipe(2, Map.of("astrafabrica:field_coil", 2, "astrafabrica:spatial_plate", 1, "astrafabrica:resonance_matrix", 1))),
            Map.entry("archive_crystal", new Recipe(1, Map.of("astrafabrica:prism_chip", 2, "minecraft:amethyst_shard", 1, "minecraft:quartz", 1))),
            Map.entry("lab_sample", new Recipe(1, Map.of("minecraft:glass_bottle", 1, "minecraft:amethyst_shard", 1, "minecraft:paper", 1))),
            Map.entry("superconductor", new Recipe(4, Map.of("astrafabrica:trinium_plate", 1, "astrafabrica:conductive_wire", 1, "astrafabrica:cryogel", 250))),
            Map.entry("fusion_injector", new Recipe(2, Map.of("astrafabrica:iridium_contact", 1, "astrafabrica:comet_cell", 1, "astrafabrica:superconductor", 1, "astrafabrica:ion_nozzle", 1))),
            Map.entry("molecular_fabricator", new Recipe(1, Map.of("astrafabrica:reinforced_frame", 2, "astrafabrica:prism_chip", 2, "astrafabrica:field_lens", 1, "astrafabrica:power_cell", 1, "astrafabrica:copper_coil", 1, "minecraft:diamond", 1))),
            Map.entry("data_scanner", new Recipe(1, Map.of("astrafabrica:machine_casing", 1, "astrafabrica:control_chip", 1,
                    "astrafabrica:copper_coil", 1, "minecraft:glass", 1, "minecraft:book", 1))),
            Map.entry("research_laboratory", new Recipe(1, Map.of("astrafabrica:reinforced_frame", 2,
                    "astrafabrica:field_lens", 2, "astrafabrica:prism_chip", 2, "astrafabrica:copper_coil", 2,
                    "astrafabrica:power_cell", 1, "minecraft:book", 1))),
            Map.entry("blueprint_archive", new Recipe(1, Map.of("astrafabrica:reinforced_frame", 1, "astrafabrica:archive_crystal", 2, "astrafabrica:power_cell", 1, "astrafabrica:control_chip", 1))),
            Map.entry("archive_repeater", new Recipe(1, Map.of("astrafabrica:archive_crystal", 1, "astrafabrica:copper_coil", 1, "astrafabrica:power_cell", 1, "minecraft:ender_pearl", 1))),
            Map.entry("portable_respirator", new Recipe(1, Map.of("astrafabrica:pressure_vessel", 1, "astrafabrica:sealed_gasket", 2, "astrafabrica:copper_coil", 1, "astrafabrica:power_cell", 1))),
            Map.entry("thermal_mantle", new Recipe(1, Map.of("minecraft:leather", 3, "astrafabrica:thermal_cell", 2, "astrafabrica:structural_plate", 1))),
            Map.entry("shielded_suit", new Recipe(1, Map.of("astrafabrica:thermal_mantle", 1, "astrafabrica:shielding_plate", 4, "astrafabrica:sealed_gasket", 1, "astrafabrica:portable_respirator", 1))),
            Map.entry("flight_suit", new Recipe(1, Map.of("astrafabrica:trinium_plate", 4, "astrafabrica:pressure_vessel", 1, "astrafabrica:sealed_gasket", 2, "minecraft:leather", 4))),
            Map.entry("expedition_suit", new Recipe(1, Map.of("astrafabrica:flight_suit", 1, "astrafabrica:shielded_suit", 1, "astrafabrica:hull_seal", 4, "astrafabrica:oxygen_membrane", 1))),
            Map.entry("hull_seal", new Recipe(8, Map.of("astrafabrica:sealed_gasket", 2, "astrafabrica:oxygen_membrane", 1, "astrafabrica:dielectric_resin", 250))),
            Map.entry("stellar_generator", new Recipe(1, Map.of("astrafabrica:reactor_heart", 1, "astrafabrica:fusion_injector", 4, "astrafabrica:reactor_bus", 4, "astrafabrica:containment_ring", 4))),
            Map.entry("assembly_drill", new Recipe(1, Map.of("astrafabrica:reinforced_frame", 1, "astrafabrica:servo_motor", 1, "astrafabrica:power_cell", 1, "astrafabrica:prism_chip", 1))));

    @Test
    void theGivenRecipesAreAsGiven() throws IOException {
        for (var given : GIVEN.entrySet()) {
            assertEquals(given.getValue(), read(RECIPES.resolve(given.getKey() + ".json")), given.getKey());
        }
    }

    @Test
    void everythingCraftedGoesBackToTheGame() throws IOException {
        // What each file asks for and what having it gives: an item of its name, or cards.
        Map<String, Set<String>> needs = new TreeMap<>();
        Map<String, Set<String>> gives = new TreeMap<>();
        try (Stream<Path> files = Files.list(RECIPES)) {
            for (Path file : files.toList()) {
                String id = "astrafabrica:" + file.getFileName().toString().replace(".json", "");
                String text = own(Files.readString(file));
                // A fuel makes energy and nothing that a recipe takes.
                if (text.contains("\"astrafabrica:stellar_fuel\"")) {
                    continue;
                }
                Set<String> need = new HashSet<>();
                Set<String> give = new HashSet<>();
                Matcher card = Pattern.compile("\"(?:card|technology|astrafabrica:technology)\"\\s*:\\s*\"([a-z0-9_.:]+)\"")
                        .matcher(text);
                boolean research = text.contains("\"astrafabrica:research\"");
                boolean scan = text.contains("\"astrafabrica:scanning\"");
                while (card.find()) {
                    (research || scan ? give : need).add("card " + card.group(1));
                }
                if (research) {
                    Matcher sample = Pattern.compile("\"(?:item|fluid)\"\\s*:\\s*\"([a-z0-9_.:]+)\"").matcher(text);
                    while (sample.find()) {
                        need.add(sample.group(1));
                    }
                    need.addAll(List.of("astrafabrica:research_laboratory", "astrafabrica:lab_sample",
                            "astrafabrica:blank_data_card"));
                } else {
                    need.addAll(read(file).inputs().keySet());
                    if (scan) {
                        need.add("astrafabrica:data_scanner");
                    } else {
                        give.add(id);
                    }
                }
                needs.put(id, need);
                gives.put(id, give);
            }
        }
        Set<String> had = new HashSet<>();
        Set<String> done = new HashSet<>();
        boolean more = true;
        while (more) {
            more = false;
            for (var one : needs.entrySet()) {
                if (one.getValue().stream().allMatch(input -> input.startsWith("minecraft:") || FOUND.contains(input)
                        || had.contains(input)) && done.add(one.getKey())) {
                    had.addAll(gives.get(one.getKey()));
                    more = true;
                }
            }
        }
        List<String> never = new ArrayList<>(needs.keySet());
        never.removeAll(done);
        assertEquals(List.of(), never, "no way to these in a world without other mods");
    }

    /** A recipe asks a shared tag, so that the same thing of another mod does; what of ours is in it. */
    private static String own(String text) throws IOException {
        Matcher tag = Pattern.compile("\"#c:([a-z0-9_/]+)\"").matcher(text);
        StringBuilder read = new StringBuilder();
        while (tag.find()) {
            String kind = tag.group(1).startsWith("dusts/") ? "item" : "fluid";
            Path file = RECIPES.resolve("../../c/tags/" + kind + "/" + tag.group(1) + ".json").normalize();
            Matcher ours = Pattern.compile("\"(astrafabrica:[a-z0-9_]+)\"").matcher(Files.readString(file));
            assertTrue(ours.find(), "nothing of ours is in " + file);
            tag.appendReplacement(read, "\"" + ours.group(1) + "\"");
        }
        return tag.appendTail(read).toString();
    }

    /** Reads a shaped or shapeless recipe whose ingredients are single items. */
    private static Recipe read(Path file) throws IOException {
        String text = own(Files.readString(file));
        Map<String, Integer> inputs = new TreeMap<>();
        Matcher pattern = Pattern.compile("\"pattern\"\\s*:\\s*\\[(.*?)]", Pattern.DOTALL).matcher(text);
        if (pattern.find()) {
            StringBuilder cells = new StringBuilder();
            Matcher row = Pattern.compile("\"([^\"]*)\"").matcher(pattern.group(1));
            while (row.find()) {
                cells.append(row.group(1));
            }
            Matcher key = Pattern.compile("\"(.)\"\\s*:\\s*\"([a-z0-9_.:]+)\"").matcher(text);
            while (key.find()) {
                char mark = key.group(1).charAt(0);
                inputs.put(key.group(2), (int) cells.chars().filter(cell -> cell == mark).count());
            }
        } else if (text.contains("\"astrafabrica:pressing\"") || text.contains("\"astrafabrica:processing\"")
                || text.contains("\"astrafabrica:fabricating\"")
                || text.contains("\"astrafabrica:scanning\"")) {
            Matcher amount = Pattern.compile("\"item\"\\s*:\\s*\"([a-z0-9_.:]+)\"\\s*,\\s*\"count\"\\s*:\\s*(\\d+)").matcher(text);
            while (amount.find()) {
                inputs.merge(amount.group(1), Integer.parseInt(amount.group(2)), Integer::sum);
            }
            if (text.contains("\"astrafabrica:scanning\"")) {
                Matcher one = Pattern.compile("\"item\"\\s*:\\s*\"([a-z0-9_.:]+)\"").matcher(text);
                while (one.find()) {
                    inputs.putIfAbsent(one.group(1), 1);
                }
            }
            // A fluid has to be made too, unless the game has it.
            Matcher fluid = Pattern.compile("\"fluid\"\\s*:\\s*\"([a-z0-9_.:]+)\"\\s*,\\s*\"amount\"\\s*:\\s*(\\d+)").matcher(
                    text.split("\"fluid_result\"")[0]);
            while (fluid.find()) {
                inputs.merge(fluid.group(1), Integer.parseInt(fluid.group(2)), Integer::sum);
            }
        } else {
            Matcher list = Pattern.compile("\"ingredients\"\\s*:\\s*\\[(.*?)]", Pattern.DOTALL).matcher(text);
            list.find();
            Matcher item = Pattern.compile("\"([a-z0-9_.:]+)\"").matcher(list.group(1));
            while (item.find()) {
                inputs.merge(item.group(1), 1, Integer::sum);
            }
        }
        Matcher count = Pattern.compile("\"count\"\\s*:\\s*(\\d+)")
                .matcher(text.substring(Math.max(0, text.indexOf("\"result"))));
        return new Recipe(count.find() ? Integer.parseInt(count.group(1)) : 1, inputs);
    }
}
