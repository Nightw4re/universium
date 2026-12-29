package com.universium.astrafabrica.air;

import com.universium.astrafabrica.core.Charge;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What {@code config/astrafabrica.json} says about dimensions and biomes: whether there is air, whether it is cold
 * enough to freeze, and whether it is a vacuum, which only a sealed suit stands. What it does not say stays open, a field at a time. A missing file is written with the defaults.
 */
final class Climate {
    /** Either of the two may be unsaid. */
    record Says(Boolean air, Boolean cold, Boolean vacuum) {
        static final Says NOTHING = new Says(null, null, null);
    }

    private static final Logger LOG = LoggerFactory.getLogger("astrafabrica");
    private static final String DEFAULTS = """
            {
              "dimensions": {
                "minecraft:overworld": {"air": true, "cold": false},
                "minecraft:the_nether": {"air": true, "cold": false},
                "minecraft:the_end": {"air": true, "cold": false}
              },
              "biomes": {},
              "largest_group": 4096,
              "largest_move": 32,
              "shield_cooldown": 10,
              "fe_per_block": 1,
              "fe_per_blast_block": 10,
              "shield_charge": 2000,
              "shield_charge_per_card": 2000,
              "shield_recharge": 5,
              "shield_recharge_per_card": 15
            }
            """;

    private Map<String, Says> dimensions = Map.of();
    private Map<String, Says> biomes = Map.of();
    /** How many blocks a group of a motion controller may hold. */
    private int largestGroup = 4096;
    /** How many blocks a group may be moved. */
    private int largestMove = 32;
    /** Seconds an energy shield stays down after it ran out of power. */
    private int shieldCooldown = 10;

    /** FE one block of a shield or of held air costs each tick. */
    private double perBlock = 1;
    /** FE a shield pays for each block it spares from a blast. */
    private double perBlast = 10;
    /** What a shield takes in before it goes down, without cards, and what a capacity card of the first level adds. */
    private long charge = 2000;
    private long chargePerCard = 2000;
    /** FE a shield takes into its charge each tick, without cards, and what a recharge card of the first level adds. */
    private long recharge = 5;
    private long rechargePerCard = 15;

    /** Reads the file again. A file that cannot be read leaves what was read before, and is told in the log. */
    void read(Path file) {
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, DEFAULTS, StandardCharsets.UTF_8);
            }
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, Says> byDimension = section(root, "dimensions");
            biomes = section(root, "biomes");
            dimensions = byDimension;
            largestGroup = root.has("largest_group") ? root.get("largest_group").getAsInt() : 4096;
            largestMove = root.has("largest_move") ? Math.max(1, root.get("largest_move").getAsInt()) : 32;
            shieldCooldown = root.has("shield_cooldown") ? Math.max(0, root.get("shield_cooldown").getAsInt()) : 10;
            perBlock = root.has("fe_per_block") ? Math.max(0, root.get("fe_per_block").getAsDouble()) : 1;
            perBlast = root.has("fe_per_blast_block") ? Math.max(0, root.get("fe_per_blast_block").getAsDouble()) : 10;
            charge = number(root, "shield_charge", 2000);
            chargePerCard = number(root, "shield_charge_per_card", 2000);
            recharge = number(root, "shield_recharge", 5);
            rechargePerCard = number(root, "shield_recharge_per_card", 15);
        } catch (IOException | RuntimeException e) {
            LOG.error("Cannot read {}", file, e);
        }
    }

    private static long number(JsonObject root, String name, long usual) {
        return root.has(name) ? Math.max(0, root.get(name).getAsLong()) : usual;
    }

    private static Map<String, Says> section(JsonObject root, String name) {
        Map<String, Says> found = new HashMap<>();
        if (root.has(name)) {
            root.getAsJsonObject(name).entrySet().forEach(entry -> {
                JsonObject says = entry.getValue().getAsJsonObject();
                found.put(entry.getKey(), new Says(flag(says, "air"), flag(says, "cold"), flag(says, "vacuum")));
            });
        }
        return found;
    }

    private static Boolean flag(JsonObject says, String name) {
        return says.has(name) ? says.get(name).getAsBoolean() : null;
    }

    Says dimension(String id) {
        return dimensions.getOrDefault(id, Says.NOTHING);
    }

    int largestMove() {
        return largestMove;
    }

    int shieldCooldown() {
        return shieldCooldown;
    }

    double perBlock() {
        return perBlock;
    }

    double perBlast() {
        return perBlast;
    }

    long charge(int cards) {
        return Charge.raised(charge, chargePerCard, cards);
    }

    long recharge(int cards) {
        return Charge.raised(recharge, rechargePerCard, cards);
    }

    int largestGroup() {
        return largestGroup;
    }

    Says biome(String id) {
        return biomes.getOrDefault(id, Says.NOTHING);
    }
}
