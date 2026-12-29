package com.universium.webcraft.exporter;

import com.google.common.collect.ImmutableMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.resources.model.EquipmentClientInfo.LayerType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ModernArmorGeometryTest {
    @Test
    void exportsAllSlotsAndBothSkinModelsFromModernBakedLayers() {
        var meshes = ModernArmorGeometry.collect(models()).getAsJsonObject("meshes");
        for (String key : List.of("mannequin", "mannequin_slim", "skin_overlay", "skin_overlay_slim", "head", "chest", "legs", "feet")) {
            int length = meshes.getAsJsonArray(key).size();
            assertTrue(length > 0, key);
            assertEquals(0, length % 32, key);
        }
        assertEquals(6 * 6 * 32, meshes.getAsJsonArray("mannequin").size());
    }

    @Test
    void armorModelOverrideKeepsInstalledDragonHelmetGeometry() throws Exception {
        var installed = System.getenv("WEBCRAFT_ARMOR_TEST_MODS");
        assumeTrue(installed != null, "Set WEBCRAFT_ARMOR_TEST_MODS to an installed FTB Evolution 2 mods directory.");
        var folder = Path.of(installed);
        URL[] jars = {mod(folder, "iceandfirece-"), mod(folder, "uranus-")};
        try (var loader = new URLClassLoader(jars, getClass().getClassLoader())) {
            String armorPackage = "com.iafenvoy.iceandfire.render.model.armor.";
            var steel = loader.loadClass(armorPackage + "DragonSteelFireArmorModel")
                    .getDeclaredMethod("createMesh", CubeDeformation.class, float.class, boolean.class)
                    .invoke(null, new CubeDeformation(1.0f), 0.0f, false);
            var scale = loader.loadClass(armorPackage + "FireDragonScaleArmorModel")
                    .getDeclaredMethod("createMesh", CubeDeformation.class, float.class)
                    .invoke(null, new CubeDeformation(1.0f), 0.0f);
            var baker = loader.loadClass("com.iafenvoy.iceandfire.render.model.armor.ArmorMeshParts");
            var bakeSlot = baker.getMethod("bakeSlot", MeshDefinition.class, EquipmentSlot.class);
            var models = models();
            var vanilla = ModernArmorGeometry.collect(models).getAsJsonObject("meshes").getAsJsonArray("head");
            for (var mesh : List.of(steel, scale)) {
                var helmet = (Model<?>) bakeSlot.invoke(null, mesh, EquipmentSlot.HEAD);
                var extension = new IClientItemExtensions() {
                    @Override
                    public Model<?> getHumanoidArmorModel(ItemStack stack, LayerType layer, Model original) {
                        return helmet;
                    }
                };
                var worn = ModernArmorGeometry.captureWorn(models,
                        vanillaModel -> extension.getGenericArmorModel(ItemStack.EMPTY, LayerType.HUMANOID, vanillaModel),
                        ItemStack.EMPTY, EquipmentSlot.HEAD, LayerType.HUMANOID);
                assertNotNull(worn);
                assertTrue(worn.size() > vanilla.size(), "Dragon details must add geometry beyond the vanilla helmet");
                String output = System.getenv("WEBCRAFT_DRAGON_MESH_OUT");
                if (mesh == scale && output != null) Files.writeString(Path.of(output), worn.toString());
            }
            assertNull(ModernArmorGeometry.captureWorn(models,
                    vanillaModel -> IClientItemExtensions.DEFAULT.getGenericArmorModel(ItemStack.EMPTY, LayerType.HUMANOID, vanillaModel),
                    ItemStack.EMPTY, EquipmentSlot.HEAD, LayerType.HUMANOID));
        }
    }

    private static URL mod(Path directory, String prefix) throws Exception {
        try (var files = Files.list(directory)) {
            return files.filter(file -> file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).startsWith(prefix))
                    .findFirst().orElseThrow().toUri().toURL();
        }
    }

    private static EntityModelSet models() {
        var roots = ImmutableMap.<ModelLayerLocation, LayerDefinition>builder();
        roots.put(ModelLayers.PLAYER, LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64));
        roots.put(ModelLayers.PLAYER_SLIM, LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64));
        var armor = HumanoidModel.createArmorMeshSet(new CubeDeformation(0.5f), new CubeDeformation(1.0f));
        ModelLayers.PLAYER_ARMOR.putFrom(armor.map(mesh -> LayerDefinition.create(mesh, 64, 32)), roots);
        return new EntityModelSet(roots.build());
    }
}
