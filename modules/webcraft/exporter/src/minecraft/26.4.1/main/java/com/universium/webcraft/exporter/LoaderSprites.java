package com.universium.webcraft.exporter;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Reading a stitched sprite, which the mod loader has to open up. */
final class LoaderSprites {
    private LoaderSprites() {}

    static int pixelArgb(TextureAtlasSprite sprite, int frame, int x, int y) {
        return sprite.getPixelARGB(frame, x, y);
    }
}
