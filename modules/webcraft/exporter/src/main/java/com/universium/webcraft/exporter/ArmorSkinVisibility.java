package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;

final class ArmorSkinVisibility {
    private static final int MAX_BYTES = 4096;
    private static final Set<String> REGIONS = Set.of("head", "chest", "legs", "feet");

    private ArmorSkinVisibility() {}

    static JsonArray read(ArmorModelAssetsExport.ResourceLoader resources, String itemId) {
        int separator = itemId.indexOf(':');
        String path = itemId.substring(0, separator + 1) + "webcraft/armor/" + itemId.substring(separator + 1) + ".json";
        try (var input = resources.open(path)) {
            if (input == null) return null;
            byte[] data = input.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) return null;
            var document = JsonParser.parseString(new String(data, StandardCharsets.UTF_8));
            if (!document.isJsonObject()) return null;
            var field = document.getAsJsonObject().get("hideSkin");
            if (field == null || !field.isJsonArray()) return null;
            var names = new LinkedHashSet<String>();
            for (var entry : field.getAsJsonArray()) {
                if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) return null;
                String name = entry.getAsString();
                if (!REGIONS.contains(name)) return null;
                names.add(name);
            }
            var result = new JsonArray();
            names.forEach(result::add);
            return result;
        } catch (IOException | JsonParseException invalidResource) {
            return null;
        }
    }
}
