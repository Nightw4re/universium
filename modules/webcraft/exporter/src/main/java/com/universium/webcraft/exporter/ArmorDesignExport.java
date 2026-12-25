package com.universium.webcraft.exporter;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.io.IOException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

final class ArmorDesignExport {
    private final Minecraft minecraft;
    private final List<Holder.Reference<TrimPattern>> patterns;
    private final List<Holder.Reference<TrimMaterial>> materials;
    private final Iterator<ResourceLocation> items;
    private final ArmorModelAssetsExport customModels;
    private final ArmorVisibilityExport visibility;
    private final UranusArmorExport uranusArmor;
    private final Set<String> capturedProfiles = new HashSet<>();
    private Holder<ArmorMaterial> trimArmor;
    private String trimProfile;
    private boolean trimLeggings;
    private int patternIndex;
    private int materialIndex;
    private boolean finished;
    private boolean manifestQueued;
    private volatile Boolean geometryNeeded;

    // The writer assembles these from captured rows and resolved texture hashes.
    private final JsonObject profiles = new JsonObject();
    private final JsonArray pieces = new JsonArray();
    private final JsonObject customMeshes = new JsonObject();

    ArmorDesignExport(Minecraft minecraft, HolderLookup.Provider registries) {
        this.minecraft = minecraft;
        visibility = new ArmorVisibilityExport(minecraft);
        uranusArmor = UranusArmorExport.find();
        customModels = new ArmorModelAssetsExport(path -> {
            var resource = minecraft.getResourceManager().getResource(ResourceLocation.parse(path));
            return resource.isPresent() ? resource.get().open() : null;
        });
        var patternLookup = registries.lookup(Registries.TRIM_PATTERN);
        var materialLookup = registries.lookup(Registries.TRIM_MATERIAL);
        patterns = patternLookup.map(ArmorDesignExport::sorted).orElseGet(List::of);
        materials = materialLookup.map(ArmorDesignExport::sorted).orElseGet(List::of);
        items = armorItems();
    }

    static Iterator<ResourceLocation> armorItems() {
        return BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> ArmorModelAssetsExport.supports(id.toString())
                        || (BuiltInRegistries.ITEM.get(id) instanceof ArmorItem armor
                        && ArmorArchiveWriter.isPlayerSlot(armor.getEquipmentSlot().getName())))
                .sorted().iterator();
    }

    DesignExport.Capture captureNext(DesignExport assets) {
        if (finished) return DesignExport.Capture.DONE;
        if (manifestQueued) {
            if (geometryNeeded == null) return DesignExport.Capture.WAITING;
            finished = true;
            if (!geometryNeeded) return DesignExport.Capture.DONE;
            var geometry = ArmorGeometryExport.collect(minecraft);
            customMeshes.entrySet().forEach(entry -> geometry.getAsJsonObject("meshes").add(entry.getKey(), entry.getValue()));
            assets.submit(writer -> assets.writeManifest(writer, "armor_geometry", geometry));
        } else if (trimArmor != null && patternIndex < patterns.size() && !materials.isEmpty()) {
            captureTrim(assets);
        } else if (items.hasNext()) {
            capturePiece(assets, items.next());
        } else {
            if (visibility.captureNext()) return DesignExport.Capture.PROGRESSED;
            manifestQueued = true;
            captureManifest(assets);
        }
        return DesignExport.Capture.PROGRESSED;
    }

    private void capturePiece(DesignExport assets, ResourceLocation id) {
        if (ArmorModelAssetsExport.supports(id.toString())) {
            captureCustomPiece(assets, id, customModels.read(id.toString()));
            return;
        }
        var armor = (ArmorItem) BuiltInRegistries.ITEM.get(id);
        if (uranusArmor != null && uranusArmor.hasRenderer(id, armor)) {
            captureCustomPiece(assets, id, uranusArmor.capture(minecraft, id, armor));
            return;
        }
        if (usesCustomModel(armor)) return;
        EquipmentSlot slot = armor.getEquipmentSlot();
        boolean leggings = slot == EquipmentSlot.LEGS;
        var material = armor.getMaterial();
        var layers = material.value().layers();
        if (layers.isEmpty()) return;
        var textures = layers.stream().map(layer -> assets.resource(layer.texture(leggings))).toList();
        var tints = layers.stream().map(ArmorMaterial.Layer::dyeable).toList();
        var materialId = material.unwrapKey().map(key -> key.location()).orElse(id);
        boolean trimmable = armor.builtInRegistryHolder().is(ItemTags.TRIMMABLE_ARMOR);
        String profile = trimmable ? materialId + (leggings ? "/inner" : "/outer") : id + "/untrimmed";
        if (trimmable && capturedProfiles.add(profile)) {
            trimArmor = material;
            trimProfile = profile;
            trimLeggings = leggings;
            patternIndex = 0;
            materialIndex = 0;
        }
        var piece = new JsonObject();
        piece.addProperty("id", id.toString());
        piece.addProperty("name", armor.getDefaultInstance().getHoverName().getString());
        piece.addProperty("slot", slot.getName());
        visibility.register(id.toString(), slot.getName());
        piece.addProperty("profile", profile);
        customModels.addSkinVisibility(piece, id.toString());
        assets.submit(writer -> {
            var rows = new JsonArray();
            for (int index = 0; index < textures.size(); index++) {
                String hash = textures.get(index).write(writer);
                if (hash == null) return;
                var row = new JsonObject();
                row.addProperty("texture", hash);
                if (tints.get(index)) row.addProperty("tint", 0xa06540);
                rows.add(row);
            }
            if (!profiles.has(profile)) profiles.add(profile, new JsonArray());
            piece.add("layers", rows);
            pieces.add(piece);
        });
    }

    private void captureCustomPiece(DesignExport assets, ResourceLocation id, ArmorModelAssetsExport.Model model) {
        if (model == null) return;
        var item = BuiltInRegistries.ITEM.get(id);
        var textures = model.parts().stream().map(part -> assets.resource(ResourceLocation.parse(part.texture()))).toList();
        var piece = option(id, item.getDefaultInstance().getHoverName().getString());
        piece.addProperty("slot", model.slot());
        visibility.register(id.toString(), model.slot());
        piece.addProperty("profile", id + "/custom");
        customModels.addSkinVisibility(piece, id.toString());
        assets.submit(writer -> {
            var layers = new JsonArray();
            for (int index = 0; index < textures.size(); index++) {
                String hash = textures.get(index).write(writer);
                if (hash == null) return;
                var layer = new JsonObject();
                layer.addProperty("texture", hash);
                layer.addProperty("mesh", model.parts().get(index).key());
                layers.add(layer);
            }
            model.parts().forEach(part -> customMeshes.add(part.key(), part.mesh()));
            piece.add("layers", layers);
            pieces.add(piece);
        });
    }

    private static boolean usesCustomModel(ArmorItem item) {
        for (var method : IClientItemExtensions.of(item).getClass().getMethods()) {
            if (method.getDeclaringClass() != IClientItemExtensions.class
                    && (method.getName().equals("getGenericArmorModel") || method.getName().equals("getHumanoidArmorModel"))) {
                return true;
            }
        }
        return false;
    }

    private void captureTrim(DesignExport assets) {
        var pattern = patterns.get(patternIndex);
        var material = materials.get(materialIndex++);
        if (materialIndex == materials.size()) {
            materialIndex = 0;
            patternIndex++;
        }
        var trim = new ArmorTrim(material, pattern);
        var sprite = minecraft.getTextureAtlas(Sheets.ARMOR_TRIMS_SHEET)
                .apply(trimLeggings ? trim.innerTexture(trimArmor) : trim.outerTexture(trimArmor));
        var texture = assets.sprite(sprite);
        String profile = trimProfile;
        var row = new JsonObject();
        row.addProperty("pattern", pattern.key().location().toString());
        row.addProperty("material", material.key().location().toString());
        boolean decal = pattern.value().decal();
        assets.submit(writer -> {
            var rows = profiles.getAsJsonArray(profile);
            if (rows == null) return;
            String hash = texture.write(writer);
            if (hash == null) return;
            row.addProperty("texture", hash);
            row.addProperty("decal", decal);
            rows.add(row);
        });
    }

    static Stream<ResourceLocation> trimItems(HolderLookup.Provider registries) {
        return Stream.concat(
                registries.lookup(Registries.TRIM_MATERIAL).stream().flatMap(HolderLookup.RegistryLookup::listElements)
                        .map(material -> BuiltInRegistries.ITEM.getKey(material.value().ingredient().value())),
                registries.lookup(Registries.TRIM_PATTERN).stream().flatMap(HolderLookup.RegistryLookup::listElements)
                        .map(pattern -> BuiltInRegistries.ITEM.getKey(pattern.value().templateItem().value())));
    }

    private void captureManifest(DesignExport assets) {
        var materialNames = new JsonArray();
        for (var material : materials) {
            var row = option(material.key().location(), material.value().description().getString());
            row.addProperty("itemId", BuiltInRegistries.ITEM.getKey(material.value().ingredient().value()).toString());
            materialNames.add(row);
        }
        var patternNames = new JsonArray();
        for (var pattern : patterns) {
            var row = option(pattern.key().location(), pattern.value().description().getString());
            row.addProperty("itemId", BuiltInRegistries.ITEM.getKey(pattern.value().templateItem().value()).toString());
            patternNames.add(row);
        }
        assets.submit(writer -> {
            if (pieces.isEmpty()) {
                assets.writeManifest(writer, "armor", null);
                geometryNeeded = false;
                return;
            }
            var result = new JsonObject();
            result.add("pieces", pieces);
            visibility.write(result, pieces);
            result.add("materials", materialNames);
            result.add("patterns", patternNames);
            result.add("profiles", ArmorArchiveWriter.compactProfiles(pieces, profiles));
            result.add("projection", ArmorProjection.front());
            assets.writeManifest(writer, "armor", result);
            geometryNeeded = true;
        });
    }

    private static JsonObject option(ResourceLocation id, String label) {
        var option = new JsonObject();
        option.addProperty("id", id.toString());
        option.addProperty("name", label);
        return option;
    }

    private static <T> List<Holder.Reference<T>> sorted(HolderLookup.RegistryLookup<T> lookup) {
        return lookup.listElements().sorted(Comparator.comparing(entry -> entry.key().location())).toList();
    }
}
