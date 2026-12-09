package com.universium.webcraft.exporter;

import net.minecraft.util.ARGB;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import java.io.IOException;

// An owned heap copy of a capture. It can be queued or dropped without retaining a native image.
record PngPixels(int width, int height, int[] rgba) {
    byte[] encode() throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) image.setRGB(x, y, ARGB.fromABGR(rgba[y * width + x]));
        }
        var output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", output)) throw new IOException("No PNG writer is available");
        return output.toByteArray();
    }

    boolean visible() {
        for (int pixel : rgba) {
            if ((pixel >>> 24) != 0) return true;
        }
        return false;
    }
}
