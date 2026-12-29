package com.universium.webcraft.exporter;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

/** The recoloured texture of an armor trim; this version stitches them into an atlas. */
final class TrimTextures {
    private TrimTextures() {}

    static Image read(Minecraft minecraft, ArmorTrim trim, EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset) {
        var spriteId = trim.layerAssetId(type.trimAssetPrefix(), asset);
        var sprite = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.ARMOR_TRIMS).getSprite(spriteId);
        var contents = sprite.contents();
        if (MissingTextureAtlasSprite.getLocation().equals(contents.name())) return null;
        int width = contents.width();
        int height = contents.height();
        if (width <= 0 || height <= 0 || width > 1024 || height > 1024) return null;
        var pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) pixels[y * width + x] = sprite.getPixelRGBA(0, x, y);
        }
        return new Image(width, height, pixels);
    }

    record Image(int width, int height, int[] argb) {}
}
