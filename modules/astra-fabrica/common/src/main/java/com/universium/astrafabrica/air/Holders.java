package com.universium.astrafabrica.air;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

/**
 * What blocks do for air, from {@code data/<mod>/ship_module/<block>.json}, the files Astra Navis reads for ships too:
 * the kinds {@code oxygen}, {@code containment} and {@code power}. Other kinds are not of this mod.
 */
record Holders(Map<Identifier, Holder> air, java.util.Set<Identifier> sources) {
    /** A generator fills up to {@code volume} blocks of a room, a shield a ball of {@code radius}. */
    record Holder(double volume, double radius, double power) {
    }

    private static final String FOLDER = "ship_module";

    static Holders read(MinecraftServer server) {
        Map<Identifier, Holder> air = new HashMap<>();
        java.util.Set<Identifier> sources = new java.util.HashSet<>();
        server.getResourceManager().listResources(FOLDER, id -> id.getPath().endsWith(".json"))
                .forEach((file, resource) -> {
                    String path = file.getPath();
                    Identifier block = Identifier.fromNamespaceAndPath(file.getNamespace(),
                            path.substring(FOLDER.length() + 1, path.length() - ".json".length()));
                    try (Reader reader = resource.openAsReader()) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        switch (json.get("kind").getAsString()) {
                            case "oxygen" -> air.put(block, new Holder(json.get("volume").getAsDouble(), 0,
                                    json.get("power").getAsDouble()));
                            case "containment" -> air.put(block, new Holder(0, json.get("radius").getAsDouble(),
                                    json.get("power").getAsDouble()));
                            case "power" -> {
                                if (json.get("output").getAsDouble() > 0) {
                                    sources.add(block);
                                }
                            }
                            default -> {
                            }
                        }
                    } catch (IOException | RuntimeException e) {
                        throw new IllegalStateException("Wrong module " + file + ": " + e.getMessage(), e);
                    }
                });
        return new Holders(air, sources);
    }
}
