package com.universium.webcraft.exporter;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.metadata.texture.PaletteMetadataSection;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.client.resources.palette.Palette;
import net.minecraft.client.resources.palette.PaletteMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

import java.io.IOException;

/** The recoloured texture of an armor trim; this version recolours a base texture with a palette when drawing. */
final class TrimTextures {
    private TrimTextures() {}

    static Image read(Minecraft minecraft, ArmorTrim trim, EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset) {
        var resources = minecraft.getResourceManager();
        Identifier texture = trim.pattern().value().assetId();
        Identifier palette = trim.material().value().paletteId();
        var equipment = equipment(resources, asset);
        if (equipment != null) {
            for (var override : equipment.trimOverrides()) {
                if (override.predicate().matches(trim)) {
                    texture = override.textureId().orElse(texture);
                    palette = override.paletteId().orElse(null);
                    break;
                }
            }
        }
        var base = texture.withPath(path -> "textures/" + type.trimAssetPrefix() + "/" + path + ".png");
        var resource = resources.getResource(base);
        if (resource.isEmpty()) return null;
        try (var stream = resource.get().open(); var image = NativeImage.read(stream)) {
            var metadata = resource.get().metadata().getSection(PaletteMetadataSection.TYPE);
            if (palette == null || metadata.isEmpty()) return copy(image);
            var mapping = PaletteMapping.create(palette(resources, metadata.get().basePalette()), palette(resources, palette));
            try (var recoloured = image.mappedCopy(mapping)) {
                return copy(recoloured);
            }
        } catch (IOException | RuntimeException error) {
            return null;
        }
    }

    private static EquipmentClientInfo equipment(ResourceManager resources, ResourceKey<EquipmentAsset> asset) {
        var resource = resources.getResource(asset.identifier().withPath(path -> "equipment/" + path + ".json"));
        if (resource.isEmpty()) return null;
        try (var reader = resource.get().openAsReader()) {
            return EquipmentClientInfo.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).result().orElse(null);
        } catch (IOException | RuntimeException error) {
            return null;
        }
    }

    private static Palette palette(ResourceManager resources, Identifier id) throws IOException {
        return Palette.load(resources.getResourceOrThrow(Palette.ID_CONVERTER.idToFile(id)));
    }

    private static Image copy(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width <= 0 || height <= 0 || width > 1024 || height > 1024) return null;
        var pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) pixels[y * width + x] = image.getPixel(x, y);
        }
        return new Image(width, height, pixels);
    }

    record Image(int width, int height, int[] argb) {}
}
