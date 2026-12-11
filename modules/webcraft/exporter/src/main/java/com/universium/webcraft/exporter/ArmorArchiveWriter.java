package com.universium.webcraft.exporter;

import com.google.common.hash.Hashing;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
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

    private static byte[] encode(JsonObject json) {
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }
}
