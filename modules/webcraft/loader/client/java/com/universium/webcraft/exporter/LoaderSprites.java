package com.universium.webcraft.exporter;

import com.universium.webcraft.loader.mixin.SpriteContentsAccessor;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Reading a stitched sprite from the image it was stitched from. */
final class LoaderSprites {
    private LoaderSprites() {}

    static int pixelArgb(TextureAtlasSprite sprite, int frame, int x, int y) {
        var contents = sprite.contents();
        var image = ((SpriteContentsAccessor) contents).webcraft$originalImage();
        int columns = image.getWidth() / contents.width();
        return image.getPixel(x + frame % columns * contents.width(), y + frame / columns * contents.height());
    }
}
