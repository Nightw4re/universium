package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ArmorMeshExportTest {
    private static final Set<String> SLOTS = Set.of("head", "chest", "legs", "feet");

    @Test
    void exportsOnlyRestingPoseFacesWithAtlasCoordinates() {
        var meshes = ArmorMeshExport.geckoArmor(new StringReader("""
                {"minecraft:geometry":[{"description":{"texture_width":64,"texture_height":64},"bones":[
                  {"name":"armorHead","cubes":[{"origin":[-4,24,-4],"size":[8,8,8],
                    "uv":{"north":{"uv":[8,8],"uv_size":[8,8]}}}]},
                  {"name":"hud","parent":"armorHead","cubes":[{"origin":[0,0,0],"size":[8,8,8],"uv":[0,0]}]}
                ]}]}
                """));
        assertEquals(Set.of("head"), meshes.keySet());
        var head = meshes.get("head");
        assertEquals(32, head.size());
        assertEquals(-0.5f, head.get(1).getAsFloat());
        assertEquals(0.125f, head.get(3).getAsFloat());
        assertEquals(-1, head.get(7).getAsInt());
    }

    @Test
    void preservesMekaMaterialsAndUsesTheHumanoidCoordinateSystem() throws Exception {
        var meshes = ArmorMeshExport.meka(new StringReader("""
                o shared_boots_leggings_left_leg_exo_frame
                v 0.25 1 -0.25
                v 0 -0.5 -0.25
                v 0.25 0 -0.25
                v 0.5 0 -0.25
                vt 0 0
                vt 1 0
                vt 1 1
                vt 0 1
                vn 0 0 -1
                usemtl 5
                f 1/1/1 2/2/1 3/3/1 4/4/1
                """));
        assertEquals(Set.of("feet", "legs"), meshes.keySet());
        var feet = meshes.get("feet").get("5");
        assertEquals(32, feet.size());
        assertEquals(-0.25f, feet.get(0).getAsFloat());
        assertEquals(0.5f, feet.get(1).getAsFloat());
        assertEquals(1, feet.get(4).getAsInt());
    }

    @Test
    void installedAtm10ModelsSupplyAllEightPieces() throws Exception {
        String installed = System.getenv("WEBCRAFT_ARMOR_TEST_MODS");
        assumeTrue(installed != null, "Set WEBCRAFT_ARMOR_TEST_MODS to an installed ATM10 mods directory.");
        Path mods = Path.of(installed);
        try (ZipFile quantum = openMod(mods, "AdvancedAE-");
             var model = reader(quantum, "assets/advanced_ae/geo/item/quantum_armor.geo.json")) {
            var slots = ArmorMeshExport.geckoArmor(model);
            assertEquals(SLOTS, slots.keySet());
            slots.values().forEach(ArmorMeshExportTest::assertMesh);
            assertTrue(quantum.getEntry("assets/advanced_ae/textures/item/quantum_armor.png").getSize() > 0);
        }
        try (ZipFile mekanism = openMod(mods, "Mekanism-");
             var model = reader(mekanism, "assets/mekanism/models/entity/mekasuit.obj")) {
            var slots = ArmorMeshExport.meka(model);
            assertEquals(SLOTS, slots.keySet());
            slots.values().forEach(parts -> parts.values().forEach(ArmorMeshExportTest::assertMesh));
        }
    }

    private static ZipFile openMod(Path mods, String prefix) throws Exception {
        try (var files = Files.list(mods)) {
            return new ZipFile(files.filter(path -> path.getFileName().toString().startsWith(prefix)).findFirst().orElseThrow().toFile());
        }
    }

    private static InputStreamReader reader(ZipFile jar, String name) throws Exception {
        return new InputStreamReader(jar.getInputStream(jar.getEntry(name)), StandardCharsets.UTF_8);
    }

    private static void assertMesh(JsonArray mesh) {
        assertTrue(mesh.size() > 0 && mesh.size() <= 16_384);
        assertEquals(0, mesh.size() % 32);
        assertTrue(mesh.asList().stream().allMatch(value -> Float.isFinite(value.getAsFloat())));
    }
}
