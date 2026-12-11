package com.universium.webcraft.exporter;

import com.google.common.hash.Hashing;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Set;

final class ArmorArchiveWriter {
    static final int TEXTURE_LIMIT = 512 * 1024;
    private static final String DIRECTORY = "designs/webcraft_designs/";
    private final Set<String> textures = new LinkedHashSet<>();

    String texture(ExportArchive.EntryWriter writer, byte[] png) throws IOException {
        if (png.length < 8 || png.length > TEXTURE_LIMIT
                || png[0] != (byte) 137 || png[1] != 80 || png[2] != 78 || png[3] != 71
                || png[4] != 13 || png[5] != 10 || png[6] != 26 || png[7] != 10) return null;
        String hash = Hashing.sha256().hashBytes(png).toString();
        if (textures.add(hash)) writer.write("textures/" + hash + ".png", png);
        return hash;
    }

    void write(ExportArchive.EntryWriter writer, JsonObject manifest, JsonObject geometry) throws IOException {
        geometry.addProperty("version", 1);
        writer.write(DIRECTORY + "armor_geometry.json", encode(geometry));
        manifest.addProperty("version", 1);
        var hashes = new JsonArray();
        textures.forEach(hashes::add);
        manifest.add("textures", hashes);
        writer.write(DIRECTORY + "armor.json", encode(manifest));
    }

    static JsonObject choice(String id, String name) {
        var option = new JsonObject();
        option.addProperty("id", id);
        option.addProperty("name", name);
        return option;
    }

    static boolean isPlayerSlot(String slot) {
        return switch (slot) {
            case "head", "chest", "legs", "feet" -> true;
            default -> false;
        };
    }

    static JsonObject compactProfiles(JsonArray pieces, JsonObject profiles) {
        var keysByRows = new HashMap<JsonArray, String>();
        var aliases = new HashMap<String, String>();
        var compact = new JsonObject();
        // Keep the first profile for each complete, ordered set of trim rows.
        for (var entry : profiles.entrySet()) {
            String key = entry.getKey();
            var rows = entry.getValue().getAsJsonArray();
            String first = keysByRows.putIfAbsent(rows, key);
            if (first == null) compact.add(key, rows);
            else aliases.put(key, first);
        }
        for (var value : pieces) {
            var piece = value.getAsJsonObject();
            String alias = aliases.get(piece.get("profile").getAsString());
            if (alias != null) piece.addProperty("profile", alias);
        }
        return compact;
    }

    private static byte[] encode(JsonObject json) {
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }
}
