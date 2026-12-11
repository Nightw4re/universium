package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ArmorArchiveWriterTest {
    private static final String DESIGNS = "designs/webcraft_designs/";
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a+V0AAAAASUVORK5CYII=");

    @Test
    void armorDesignsUsePlayerSlots() {
        for (String slot : List.of("head", "chest", "legs", "feet")) {
            assertTrue(ArmorArchiveWriter.isPlayerSlot(slot));
        }
        for (String slot : List.of("body", "mainhand", "offhand")) {
            assertFalse(ArmorArchiveWriter.isPlayerSlot(slot));
        }
    }

    @Test
    void sharesOnlyIdenticalTrimProfilesAndRepointsPieces() {
        var profiles = JsonParser.parseString("""
                {
                  "test:iron/outer":[{"pattern":"test:stripe","material":"test:gold","texture":"outer","decal":false}],
                  "test:steel/outer":[{"pattern":"test:stripe","material":"test:gold","texture":"outer","decal":false}],
                  "test:iron/inner":[{"pattern":"test:stripe","material":"test:gold","texture":"inner","decal":false}],
                  "test:decal/outer":[{"pattern":"test:stripe","material":"test:gold","texture":"outer","decal":true}]
                }
                """).getAsJsonObject();
        var pieces = JsonParser.parseString("""
                [{"profile":"test:steel/outer"},{"profile":"test:iron/inner"},
                 {"profile":"test:decal/outer"},{"profile":"test:custom/no_trims"}]
                """).getAsJsonArray();
        var originalPieces = pieces.deepCopy();

        var compact = ArmorArchiveWriter.compactProfiles(pieces, profiles);

        assertEquals(3, compact.size());
        assertFalse(compact.has("test:steel/outer"));
        assertEquals("test:iron/outer", pieces.get(0).getAsJsonObject().get("profile").getAsString());
        for (int i = 0; i < pieces.size(); i++) {
            String original = originalPieces.get(i).getAsJsonObject().get("profile").getAsString();
            String updated = pieces.get(i).getAsJsonObject().get("profile").getAsString();
            assertEquals(profiles.get(original), compact.get(updated));
        }
    }

    @Test
    void geckoArmorAppliesParentBoneRotationToOrnaments() {
        var meshes = ArmorMeshExport.geckoArmor(new StringReader("""
                {"minecraft:geometry":[{"description":{"texture_width":128,"texture_height":128},"bones":[
                  {"name":"armorHead","pivot":[0,24,0],"rotation":[0,0,90]},
                  {"name":"jewel","parent":"armorHead","cubes":[{"origin":[1,24,-4],"size":[1,1,1],
                    "uv":{"north":{"uv":[8,8],"uv_size":[1,1]}}}]}
                ]}]}
                """));
        var head = meshes.get("head");
        assertEquals(32, head.size());
        assertEquals(-0.0625f, head.get(0).getAsFloat());
        assertEquals(-0.125f, head.get(1).getAsFloat());
    }

    @Test
    void writesReferencedPngAndGeometryTogether(@TempDir Path temp) throws Exception {
        Path path = temp.resolve("armor.zip");
        var mesh = new JsonArray();
        for (int i = 0; i < 32; i++) mesh.add(0);
        try (var archive = new ExportArchive(path)) {
            archive.finish(writer -> {
                var armor = new ArmorArchiveWriter();
                var geometry = new JsonObject();
                var meshes = new JsonObject();
                geometry.add("meshes", meshes);
                var pieces = new JsonArray();
                var hash = armor.texture(writer, PNG);
                assertEquals(hash, armor.texture(writer, PNG));
                addPiece(pieces, meshes, "test:helmet", "head", hash, "test:helmet/base", mesh);
                armor.write(writer, manifest(pieces), geometry);
            });
            awaitArchive(archive);
        }
        try (var zip = new ZipFile(path.toFile())) {
            var manifest = json(zip, DESIGNS + "armor.json");
            var geometry = json(zip, DESIGNS + "armor_geometry.json");
            var expected = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(PNG));
            assertEquals(1, manifest.getAsJsonArray("textures").size());
            assertEquals(expected, manifest.getAsJsonArray("textures").get(0).getAsString());
            assertEquals(expected, manifest.getAsJsonArray("pieces").get(0).getAsJsonObject()
                    .getAsJsonArray("layers").get(0).getAsJsonObject().get("texture").getAsString());
            assertEquals(mesh, geometry.getAsJsonObject("meshes").getAsJsonArray("test:helmet/base"));
            assertNotNull(zip.getEntry("textures/" + expected + ".png"));
        }
    }

    @Test
    void bakesInstalledModAssetsIntoCatalogFixture() throws Exception {
        String mods = System.getenv("WEBCRAFT_ARMOR_TEST_MODS");
        String output = System.getenv("WEBCRAFT_ARMOR_TEST_ARCHIVE");
        String mannequin = System.getenv("WEBCRAFT_ARMOR_TEST_GEOMETRY");
        assumeTrue(mods != null && output != null && mannequin != null);
        Path folder = Path.of(mods);
        var geometry = JsonParser.parseString(Files.readString(Path.of(mannequin))).getAsJsonObject();
        var meshes = geometry.getAsJsonObject("meshes");
        try (var quantum = openMod(folder, "AdvancedAE-");
             var mekanism = openOptionalMod(folder, "Mekanism-");
             var railcraft = openOptionalMod(folder, "railcraft-reborn-");
             var ftbArmor = openOptionalMod(folder, "ftb-armory-");
             var archive = new ExportArchive(Path.of(output))) {
            var modPaths = new HashMap<>(Map.of("advanced_ae", quantum));
            if (mekanism != null) modPaths.put("mekanism", mekanism);
            if (railcraft != null) modPaths.put("railcraft", railcraft);
            if (ftbArmor != null) modPaths.put("ftbarmory", ftbArmor);
            var custom = new ArmorModelAssetsExport(path -> {
                var bytes = resource(modPaths, path);
                return bytes == null ? null : new ByteArrayInputStream(bytes);
            });
            archive.finish(writer -> {
                var armor = new ArmorArchiveWriter();
                var pieces = new JsonArray();
                for (String id : List.of("quantum_helmet", "quantum_chestplate", "quantum_leggings", "quantum_boots")) {
                    addInstalledPiece(writer, armor, pieces, meshes, modPaths, custom, "advanced_ae:" + id);
                }
                if (mekanism != null) {
                    for (String id : List.of("mekasuit_helmet", "mekasuit_bodyarmor", "mekasuit_pants", "mekasuit_boots")) {
                        addInstalledPiece(writer, armor, pieces, meshes, modPaths, custom, "mekanism:" + id);
                    }
                }
                if (ftbArmor != null) {
                    for (String material : List.of("aurichalcum", "adamantite", "aeternium")) {
                        for (String slot : List.of("helmet", "chestplate", "leggings", "boots")) {
                            String id = "ftbarmory:" + material + "_" + slot;
                            assertTrue(ArmorModelAssetsExport.supports(id));
                            var model = custom.read(id);
                            assertNotNull(model, id);
                            assertEquals("ftbarmory:textures/item/" + material + "_armor.png", model.parts().getFirst().texture());
                            addInstalledPiece(writer, armor, pieces, meshes, modPaths, custom, id);
                        }
                    }
                }
                if (railcraft != null) {
                    for (var item : Map.of("helmet", "head", "chestplate", "chest", "leggings", "legs", "boots", "feet").entrySet()) {
                        String path = "steel_" + item.getKey();
                        assertNotNull(resource(modPaths, "railcraft:models/item/" + path + ".json"));
                        int layer = item.getKey().equals("leggings") ? 2 : 1;
                        var hash = armor.texture(writer, resource(modPaths, "railcraft:textures/models/armor/steel_layer_" + layer + ".png"));
                        assertNotNull(hash);
                        var layers = new JsonArray();
                        var texture = new JsonObject();
                        texture.addProperty("texture", hash);
                        layers.add(texture);
                        addPiece(pieces, "railcraft:" + path, item.getValue(), layers);
                    }
                }
                writer.write("format.txt", ("webcraft-previews-v1/" + (railcraft == null ? "26.1.2" : "1.21.1") + "\n")
                        .getBytes(StandardCharsets.US_ASCII));
                writer.write("catalog.json", "[]".getBytes(StandardCharsets.US_ASCII));
                armor.write(writer, manifest(pieces), geometry);
            });
            awaitArchive(archive);
        }
    }

    private static void addInstalledPiece(ExportArchive.EntryWriter writer, ArmorArchiveWriter armor, JsonArray pieces, JsonObject meshes,
                                          Map<String, ZipFile> mods, ArmorModelAssetsExport custom, String id) throws IOException {
        var piece = custom.read(id);
        assertNotNull(piece, id);
        var layers = new JsonArray();
        for (var part : piece.parts()) {
            var hash = armor.texture(writer, resource(mods, part.texture()));
            assertNotNull(hash);
            var texture = new JsonObject();
            texture.addProperty("texture", hash);
            texture.addProperty("mesh", part.key());
            layers.add(texture);
            meshes.add(part.key(), part.mesh());
        }
        addPiece(pieces, id, piece.slot(), layers);
    }

    private static void addPiece(JsonArray pieces, JsonObject meshes, String id, String slot, String hash, String key, JsonArray mesh) {
        var layer = new JsonObject();
        layer.addProperty("texture", hash);
        layer.addProperty("mesh", key);
        var layers = new JsonArray();
        layers.add(layer);
        addPiece(pieces, id, slot, layers);
        meshes.add(key, mesh);
    }

    private static void addPiece(JsonArray pieces, String id, String slot, JsonArray layers) {
        var piece = ArmorArchiveWriter.choice(id, id);
        piece.addProperty("slot", slot);
        piece.addProperty("profile", id + "/fixture");
        piece.add("layers", layers);
        pieces.add(piece);
    }

    private static JsonObject manifest(JsonArray pieces) {
        var manifest = new JsonObject();
        manifest.add("pieces", pieces);
        manifest.add("profiles", new JsonObject());
        manifest.add("materials", new JsonArray());
        manifest.add("patterns", new JsonArray());
        manifest.add("projection", ArmorProjection.front());
        return manifest;
    }

    private static byte[] resource(Map<String, ZipFile> mods, String path) throws java.io.IOException {
        var parts = path.split(":", 2);
        var jar = mods.get(parts[0]);
        if (jar == null) return null;
        var entry = jar.getEntry("assets/" + parts[0] + "/" + parts[1]);
        if (entry == null) return null;
        try (var input = jar.getInputStream(entry)) {
            return input.readAllBytes();
        }
    }

    private static ZipFile openMod(Path mods, String prefix) throws Exception {
        var archive = openOptionalMod(mods, prefix);
        assertNotNull(archive, prefix);
        return archive;
    }

    private static ZipFile openOptionalMod(Path mods, String prefix) throws java.io.IOException {
        try (var files = Files.list(mods)) {
            var match = files.filter(path -> path.getFileName().toString().startsWith(prefix)).findFirst();
            return match.isPresent() ? new ZipFile(match.get().toFile()) : null;
        }
    }

    private static JsonObject json(ZipFile zip, String path) throws Exception {
        try (var reader = new InputStreamReader(zip.getInputStream(zip.getEntry(path)), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static void awaitArchive(ExportArchive archive) {
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            while (!archive.finished()) Thread.sleep(5);
            assertTrue(archive.finished());
        });
    }
}
