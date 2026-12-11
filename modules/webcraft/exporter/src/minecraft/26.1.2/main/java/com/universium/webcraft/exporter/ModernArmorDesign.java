package com.universium.webcraft.exporter;

import com.google.common.hash.Hashing;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

final class ModernArmorDesign {
    private static final Set<EquipmentSlot> SLOTS = Set.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    @FunctionalInterface
    private interface Texture {
        byte[] read() throws IOException;
    }

    private record Layer(Texture image, Integer tint, boolean requiresDye, ArmorModelAssetsExport.Part model) {}
    private record TrimProfile(String id, ResourceKey<EquipmentAsset> asset, EquipmentClientInfo.LayerType type) {}

    record TrimItems(Map<Identifier, Identifier> materials, Map<Identifier, Identifier> patterns) {
        Stream<Identifier> ids() {
            return Stream.concat(materials.values().stream(), patterns.values().stream()).distinct().sorted();
        }
    }

    private final Minecraft minecraft;
    private final TrimItems trimItems;
    private final ExportArchive archive;
    private final ArmorModelAssetsExport customModels;
    private final ArmorVisibilityExport visibility;
    private final Iterator<Identifier> items;
    private final List<Holder.Reference<TrimPattern>> patterns;
    private final List<Holder.Reference<TrimMaterial>> materials;
    private final Set<String> scheduledProfiles = new HashSet<>();
    private final Map<ResourceKey<EquipmentAsset>, List<EquipmentClientInfo.Layer>> innerLayers = new HashMap<>();
    private final Map<ResourceKey<EquipmentAsset>, List<EquipmentClientInfo.Layer>> outerLayers = new HashMap<>();
    private TrimProfile trim;
    private int patternIndex;
    private int materialIndex;

    // Mutable results belong to the archive thread, in submission order.
    private final ArmorArchiveWriter output = new ArmorArchiveWriter();
    private final JsonArray pieces = new JsonArray();
    private final JsonObject profiles = new JsonObject();
    private final JsonObject meshes = new JsonObject();

    ModernArmorDesign(Minecraft minecraft, HolderLookup.Provider registries, ExportArchive archive, TrimItems trimItems) {
        this.minecraft = minecraft;
        visibility = new ArmorVisibilityExport(minecraft);
        this.trimItems = trimItems;
        this.archive = archive;
        customModels = new ArmorModelAssetsExport(path -> {
            var resource = minecraft.getResourceManager().getResource(Identifier.parse(path));
            return resource.isPresent() ? resource.get().open() : null;
        });
        patterns = registries.lookup(Registries.TRIM_PATTERN).map(ModernArmorDesign::sorted).orElseGet(List::of);
        materials = registries.lookup(Registries.TRIM_MATERIAL).map(ModernArmorDesign::sorted).orElseGet(List::of);
        items = armorItems();
    }

    static Iterator<Identifier> armorItems() {
        return BuiltInRegistries.ITEM.keySet().stream().filter(id -> {
            var armor = BuiltInRegistries.ITEM.getValue(id).components().get(DataComponents.EQUIPPABLE);
            return ArmorModelAssetsExport.supports(id.toString())
                    || (armor != null && SLOTS.contains(armor.slot()) && armor.assetId().isPresent());
        }).sorted().iterator();
    }

    static CompletableFuture<TrimItems> trimItems(Minecraft minecraft) {
        var materials = new HashMap<Identifier, Identifier>();
        BuiltInRegistries.ITEM.keySet().stream().sorted().forEach(id -> {
            var material = BuiltInRegistries.ITEM.getValue(id).components().get(DataComponents.PROVIDES_TRIM_MATERIAL);
            if (material != null) material.unwrapKey().ifPresent(key -> materials.putIfAbsent(key.identifier(), id));
        });
        var server = minecraft.getSingleplayerServer();
        if (server == null) return CompletableFuture.completedFuture(new TrimItems(materials, Map.of()));
        return server.submit(() -> {
            var patterns = new HashMap<Identifier, Identifier>();
            for (var holder : server.getRecipeManager().getRecipes()) {
                if (!(holder.value() instanceof SmithingTrimRecipe recipe)) continue;
                var template = recipe.templateIngredient().stream().flatMap(ingredient -> ingredient.items())
                        .map(item -> BuiltInRegistries.ITEM.getKey(item.value())).min(Comparator.naturalOrder());
                if (template.isEmpty()) continue;
                for (var display : recipe.display()) {
                    if (display instanceof SmithingRecipeDisplay smithing &&
                            smithing.result() instanceof SlotDisplay.SmithingTrimDemoSlotDisplay result) {
                        result.pattern().unwrapKey().ifPresent(key -> patterns.merge(key.identifier(), template.get(),
                                (first, second) -> first.compareTo(second) <= 0 ? first : second));
                    }
                }
            }
            return new TrimItems(materials, patterns);
        });
    }

    private static JsonObject trimChoice(Identifier id, String label, Map<Identifier, Identifier> items) {
        var row = ArmorArchiveWriter.choice(id.toString(), label);
        var item = items.get(id);
        if (item != null) row.addProperty("itemId", item.toString());
        return row;
    }

    boolean captureNext() {
        if (trim != null && patternIndex < patterns.size() && !materials.isEmpty()) {
            captureTrim();
            return true;
        }
        if (items.hasNext()) {
            capturePiece(items.next());
            return true;
        }
        if (visibility.captureNext()) return true;
        var geometry = ModernArmorGeometry.collect(minecraft.getEntityModels());
        var materialNames = new JsonArray();
        materials.forEach(material -> materialNames.add(trimChoice(
                material.key().identifier(), material.value().description().getString(), trimItems.materials())));
        var patternNames = new JsonArray();
        patterns.forEach(pattern -> patternNames.add(trimChoice(
                pattern.key().identifier(), pattern.value().description().getString(), trimItems.patterns())));
        archive.submit(writer -> {
            if (pieces.isEmpty()) return;
            meshes.entrySet().forEach(entry -> geometry.getAsJsonObject("meshes").add(entry.getKey(), entry.getValue()));
            var manifest = new JsonObject();
            manifest.add("pieces", pieces);
            visibility.write(manifest, pieces);
            manifest.add("materials", materialNames);
            manifest.add("patterns", patternNames);
            manifest.add("profiles", profiles);
            manifest.add("projection", ArmorProjection.front());
            output.write(writer, manifest, geometry);
        });
        return false;
    }

    private void capturePiece(Identifier id) {
        var stack = BuiltInRegistries.ITEM.getValue(id).getDefaultInstance();
        if (ArmorModelAssetsExport.supports(id.toString())) {
            var model = customModels.read(id.toString());
            if (model == null) return;
            var layers = model.parts().stream().map(part ->
                    new Layer(texture(Identifier.parse(part.texture())), null, false, part)).toList();
            queuePiece(id, stack, model.slot(), id + "/custom", layers, null);
            return;
        }

        var equipment = stack.get(DataComponents.EQUIPPABLE);
        var slot = equipment.slot();
        var asset = equipment.assetId().orElseThrow();
        boolean inner = slot == EquipmentSlot.LEGS;
        var layerType = inner ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID;
        var original = (inner ? innerLayers : outerLayers).computeIfAbsent(asset, key -> equipmentLayers(key, layerType));
        if (original.isEmpty()) return;
        JsonArray mesh;
        try {
            mesh = ModernArmorGeometry.captureWorn(minecraft.getEntityModels(), IClientItemExtensions.of(stack), stack, slot, layerType);
        } catch (RuntimeException | LinkageError error) {
            LogUtils.getLogger().warn("Could not export worn armor geometry for {}", id, error);
            return;
        }
        var layers = new ArrayList<Layer>();
        for (var layer : original) {
            var location = ClientHooks.getArmorTexture(stack, layerType, layer, layer.getTextureLocation(layerType));
            Integer tint = layer.dyeable().isPresent() ? layer.dyeable().get().colorWhenUndyed().orElse(0xffffff) & 0xffffff : null;
            boolean requiresDye = layer.dyeable().isPresent() && layer.dyeable().get().colorWhenUndyed().isEmpty();
            layers.add(new Layer(texture(location), tint, requiresDye, null));
        }
        boolean trimmable = stack.is(ItemTags.TRIMMABLE_ARMOR);
        String profile = trimmable ? asset.identifier() + (inner ? "/inner" : "/outer") : id + "/untrimmed";
        if (trimmable && scheduledProfiles.add(profile)) {
            trim = new TrimProfile(profile, asset, layerType);
            patternIndex = 0;
            materialIndex = 0;
        }
        queuePiece(id, stack, slot.getName(), profile, layers, mesh);
    }

    private void queuePiece(Identifier id, ItemStack stack, String slot, String profile, List<Layer> layers, JsonArray mesh) {
        var piece = ArmorArchiveWriter.choice(id.toString(), stack.getHoverName().getString());
        piece.addProperty("slot", slot);
        visibility.register(id.toString(), slot);
        piece.addProperty("profile", profile);
        customModels.addSkinVisibility(piece, id.toString());
        archive.submit(writer -> {
            var rows = new JsonArray();
            for (var layer : layers) {
                var png = layer.image().read();
                String hash = png == null ? null : output.texture(writer, png);
                if (hash == null) return;
                var row = new JsonObject();
                row.addProperty("texture", hash);
                if (layer.tint() != null) row.addProperty("tint", layer.tint());
                if (layer.requiresDye()) row.addProperty("requiresDye", true);
                if (layer.model() != null) row.addProperty("mesh", layer.model().key());
                rows.add(row);
            }
            layers.stream().filter(layer -> layer.model() != null)
                    .forEach(layer -> meshes.add(layer.model().key(), layer.model().mesh()));
            if (mesh != null) {
                String key = "webcraft:armor/" + Hashing.sha256().hashString(mesh.toString(), StandardCharsets.UTF_8);
                meshes.add(key, mesh);
                piece.addProperty("mesh", key);
            }
            piece.add("layers", rows);
            pieces.add(piece);
        });
    }

    private List<EquipmentClientInfo.Layer> equipmentLayers(ResourceKey<EquipmentAsset> asset, EquipmentClientInfo.LayerType layerType) {
        var resource = minecraft.getResourceManager().getResource(asset.identifier().withPath(path -> "equipment/" + path + ".json"));
        if (resource.isEmpty()) return List.of();
        try (var reader = resource.get().openAsReader()) {
            return EquipmentClientInfo.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).result()
                    .map(data -> data.getLayers(layerType)).orElseGet(List::of);
        } catch (IOException | RuntimeException error) {
            return List.of();
        }
    }

    private Texture texture(Identifier path) {
        var resource = minecraft.getResourceManager().getResource(path);
        if (resource.isEmpty()) return () -> null;
        return () -> {
            try (var stream = resource.get().open()) {
                return stream.readNBytes(ArmorArchiveWriter.TEXTURE_LIMIT + 1);
            }
        };
    }

    private void captureTrim() {
        var profile = trim;
        var pattern = patterns.get(patternIndex);
        var material = materials.get(materialIndex++);
        if (materialIndex == materials.size()) {
            materialIndex = 0;
            patternIndex++;
        }
        var spriteId = new ArmorTrim(material, pattern).layerAssetId(profile.type().trimAssetPrefix(), profile.asset());
        var sprite = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.ARMOR_TRIMS).getSprite(spriteId);
        var contents = sprite.contents();
        if (MissingTextureAtlasSprite.getLocation().equals(contents.name())) return;
        int width = contents.width();
        int height = contents.height();
        if (width <= 0 || height <= 0 || width > 1024 || height > 1024) return;
        var pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = sprite.getPixelRGBA(0, x, y);
                pixels[y * width + x] = (argb & 0xff00ff00) | ((argb & 0xff) << 16) | ((argb >>> 16) & 0xff);
            }
        }
        var png = new PngPixels(width, height, pixels);
        var row = new JsonObject();
        row.addProperty("pattern", pattern.key().identifier().toString());
        row.addProperty("material", material.key().identifier().toString());
        row.addProperty("decal", pattern.value().decal());
        archive.submit(writer -> {
            String hash = output.texture(writer, png.encode());
            if (hash == null) return;
            row.addProperty("texture", hash);
            if (!profiles.has(profile.id())) profiles.add(profile.id(), new JsonArray());
            profiles.getAsJsonArray(profile.id()).add(row);
        });
    }

    private static <T> List<Holder.Reference<T>> sorted(HolderLookup.RegistryLookup<T> lookup) {
        return lookup.listElements().sorted(Comparator.comparing(entry -> entry.key().identifier())).toList();
    }
}
