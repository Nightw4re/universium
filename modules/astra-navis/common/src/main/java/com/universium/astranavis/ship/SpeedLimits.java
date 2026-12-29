package com.universium.astranavis.ship;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The most ships fly in each dimension, from {@code config/astranavis-server.json}. A limit is one number, or a list
 * by the tier of the best engine: without a card, then I to VI. It is set for a dimension, for a group of dimensions
 * named in the file, for {@code weightless} ones or as the {@code default}; the first of these that says something
 * wins, in that order.
 */
public final class SpeedLimits {
    private static final Logger LOG = LoggerFactory.getLogger("astranavis");
    private static final String STANDARD = """
            {
              "groups": {
                "planets": []
              },
              "top_speed": {
                "default": 50,
                "planets": 50,
                "weightless": [50, 70, 90, 120, 150]
              },
              "ship": {
                "max_mass": 0,
                "max_engines": 0,
                "travel_reserve": 0
              }
            }
            """;

    private final Map<String, double[]> limits;
    private final Map<String, List<String>> groups;

    /**
     * What a server allows a ship, 0 for no limit: the most blocks and engines it is put together from, and the energy
     * in FE it has to hold to leave a dimension.
     */
    public record Profile(int maxMass, int maxEngines, long travelReserve) {
    }

    private Profile profile = new Profile(0, 0, 0);

    public Profile profile() {
        return profile;
    }

    private SpeedLimits(Map<String, double[]> limits, Map<String, List<String>> groups) {
        this.limits = limits;
        this.groups = groups;
    }

    /** Throws when the text is not as described above. */
    public static SpeedLimits parse(String text) {
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        Map<String, List<String>> groups = new LinkedHashMap<>();
        if (json.has("groups")) {
            json.getAsJsonObject("groups").entrySet().forEach(group -> {
                List<String> dimensions = new ArrayList<>();
                group.getValue().getAsJsonArray().forEach(one -> dimensions.add(one.getAsString()));
                groups.put(group.getKey(), dimensions);
            });
        }
        Map<String, double[]> limits = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("top_speed").entrySet()) {
            double[] tiers = new double[7];
            for (int tier = 0; tier < tiers.length; tier++) {
                JsonElement value = entry.getValue();
                // A shorter list goes on as it ended.
                tiers[tier] = value.isJsonArray() ? value.getAsJsonArray()
                        .get(Math.min(tier, value.getAsJsonArray().size() - 1)).getAsDouble() : value.getAsDouble();
                if (!(tiers[tier] >= 1 && tiers[tier] <= 200)) {
                    throw new IllegalArgumentException("A speed is from 1 to 200: " + entry.getKey());
                }
            }
            limits.put(entry.getKey(), tiers);
        }
        SpeedLimits read = new SpeedLimits(limits, groups);
        if (json.has("ship")) {
            JsonObject ship = json.getAsJsonObject("ship");
            read.profile = new Profile((int) number(ship, "max_mass"), (int) number(ship, "max_engines"),
                    number(ship, "travel_reserve"));
        }
        return read;
    }

    private static long number(JsonObject json, String name) {
        long value = json.has(name) ? json.get(name).getAsLong() : 0;
        if (value < 0) {
            throw new IllegalArgumentException(name + " is 0 or more");
        }
        return value;
    }

    public static SpeedLimits standard() {
        return parse(STANDARD);
    }

    public double limit(String dimension, boolean weightless, int tier) {
        double[] found = limits.get(dimension);
        if (found == null) {
            found = groups.entrySet().stream().filter(group -> group.getValue().contains(dimension))
                    .map(group -> limits.get(group.getKey())).filter(java.util.Objects::nonNull)
                    .findFirst().orElse(null);
        }
        if (found == null && weightless) {
            found = limits.get("weightless");
        }
        if (found == null) {
            found = limits.getOrDefault("default", new double[] {50, 50, 50, 50, 50, 50, 50});
        }
        return found[Math.clamp(tier, 0, found.length - 1)];
    }

    /** The file of a server, read again when it changed. */
    public static final class File {
        private final Path path;
        private FileTime read;
        private SpeedLimits limits = standard();

        public File(Path path) {
            this.path = path;
        }

        /** True when what the file says may be other than before. */
        public boolean look() {
            try {
                if (Files.notExists(path)) {
                    Files.createDirectories(path.getParent());
                    Files.writeString(path, STANDARD);
                }
                FileTime now = Files.getLastModifiedTime(path);
                if (now.equals(read)) {
                    return false;
                }
                read = now;
                limits = parse(Files.readString(path));
                return true;
            } catch (IOException | RuntimeException e) {
                LOG.warn("Could not read {}, the speeds stay as they were: {}", path, e.toString());
                return false;
            }
        }

        public SpeedLimits limits() {
            return limits;
        }
    }
}
