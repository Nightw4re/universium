package com.universium.astranavis.ship;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.universium.astranavis.core.ModuleKind;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

/**
 * What each block does in a ship: {@code data/<mod>/ship_module/<block>.json}. Read when a ship is put together, so
 * that data packs can change it and other mods can add their blocks.
 */
public final class ModuleData {
    private static final String FOLDER = "ship_module";

    private ModuleData() {
    }

    private static MinecraftServer of;
    private static int at;
    private static Map<Identifier, ModuleKind> last;

    /** As {@link #read}, read again at most once a second: for what looks every tick. */
    public static Map<Identifier, ModuleKind> cached(MinecraftServer server) {
        if (of != server || server.getTickCount() - at >= 20) {
            last = read(server);
            of = server;
            at = server.getTickCount();
        }
        return last;
    }

    /** By the id of the block. Throws with the name of the file when one is wrong. */
    public static Map<Identifier, ModuleKind> read(MinecraftServer server) {
        Map<Identifier, ModuleKind> found = new HashMap<>();
        server.getResourceManager().listResources(FOLDER, id -> id.getPath().endsWith(".json"))
                .forEach((file, resource) -> {
                    String path = file.getPath();
                    Identifier block = Identifier.fromNamespaceAndPath(file.getNamespace(),
                            path.substring(FOLDER.length() + 1, path.length() - ".json".length()));
                    try (Reader reader = resource.openAsReader()) {
                        found.put(block, parse(JsonParser.parseReader(reader).getAsJsonObject()));
                    } catch (IOException | RuntimeException e) {
                        throw new IllegalStateException("Wrong ship module " + file + ": " + e.getMessage(), e);
                    }
                });
        return found;
    }

    private static ModuleKind parse(JsonObject json) {
        String kind = null;
        Map<String, Double> numbers = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (entry.getKey().equals("kind")) {
                kind = entry.getValue().getAsString();
            } else {
                numbers.put(entry.getKey(), entry.getValue().getAsDouble());
            }
        }
        if (kind == null) {
            throw new IllegalArgumentException("it has no kind");
        }
        return ModuleKind.of(kind, numbers);
    }
}
