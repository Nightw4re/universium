package com.universium.webcraft.exporter;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiItemAtlas;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;
import java.util.Set;

final class InventoryIconRenderer implements AutoCloseable {
    static final int SIZE = 64;
    private static final int SLOT = 48;
    private static final int BORDER = (SIZE - SLOT) / 2;
    private static final int[] PACK_PARAMETERS = {GL11C.GL_PACK_ALIGNMENT, GL11C.GL_PACK_ROW_LENGTH,
            GL11C.GL_PACK_SKIP_PIXELS, GL11C.GL_PACK_SKIP_ROWS};
    private static final int[] TIGHT_PACK = {4, 0, 0, 0};

    private final Minecraft minecraft;
    private final GuiItemAtlas atlas;
    private final int readFramebuffer;

    InventoryIconRenderer(Minecraft minecraft) {
        if (!(minecraft.getMainRenderTarget().getColorTexture() instanceof GlTexture)) {
            throw new IllegalStateException("Inventory preview readback requires OpenGL");
        }
        this.minecraft = minecraft;
        var gameRenderer = minecraft.gameRenderer;
        atlas = new GuiItemAtlas(gameRenderer.getSubmitNodeStorage(), gameRenderer.getFeatureRenderDispatcher(),
                minecraft.renderBuffers().bufferSource(), GuiItemAtlas.computeTextureSizeFor(SLOT, 1), SLOT);
        readFramebuffer = GL30C.glGenFramebuffers();
    }

    PngPixels render(ItemStack stack) {
        RenderSystem.assertOnRenderThread();
        var state = new TrackingItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(state, DomumPreviewStacks.withDefaultMaterials(stack),
                ItemDisplayContext.GUI, minecraft.level, minecraft.player, 0);
        if (state.isEmpty() || !atlas.tryPrepareFor(Set.of(state.getModelIdentity()))) return null;
        RenderSystem.backupProjectionMatrix();
        var previousColor = RenderSystem.outputColorTextureOverride;
        var previousDepth = RenderSystem.outputDepthTextureOverride;
        try {
            var slot = atlas.getOrUpdate(state);
            if (slot == null) return null;
            var image = read(slot);
            return image.visible() ? image : null;
        } finally {
            RenderSystem.outputColorTextureOverride = previousColor;
            RenderSystem.outputDepthTextureOverride = previousDepth;
            RenderSystem.disableScissorForRenderTypeDraws();
            RenderSystem.restoreProjectionMatrix();
            atlas.endFrame();
        }
    }

    private PngPixels read(GuiItemAtlas.SlotView slot) {
        if (!(slot.textureView().texture() instanceof GlTexture texture)) {
            throw new IllegalStateException("Inventory preview readback requires OpenGL");
        }
        int previousRead = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
        GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
        try (var memory = MemoryStack.stackPush()) {
            GL30C.glFramebufferTexture2D(GL30C.GL_READ_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0,
                    GL11C.GL_TEXTURE_2D, texture.glId(), 0);
            var pixels = memory.mallocInt(SLOT * SLOT);
            int x = Math.round(slot.u0() * atlas.textureSize());
            int y = Math.round(slot.v1() * atlas.textureSize());
            readPackedPixels(x, y, pixels, memory);
            int[] image = new int[SIZE * SIZE];
            for (int row = 0; row < SLOT; row++) {
                pixels.get((SLOT - 1 - row) * SLOT, image, (row + BORDER) * SIZE + BORDER, SLOT);
            }
            return new PngPixels(SIZE, SIZE, image);
        } finally {
            GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, previousRead);
        }
    }

    private static void readPackedPixels(int x, int y, IntBuffer pixels, MemoryStack memory) {
        int previousBuffer = GL11C.glGetInteger(GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
        var previousPack = memory.mallocInt(PACK_PARAMETERS.length);
        for (int i = 0; i < PACK_PARAMETERS.length; i++) {
            previousPack.put(i, GL11C.glGetInteger(PACK_PARAMETERS[i]));
        }
        // Other renderers may leave a row stride, skips or a pack buffer bound.
        try {
            if (previousBuffer != 0) GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, 0);
            for (int i = 0; i < PACK_PARAMETERS.length; i++) {
                if (previousPack.get(i) != TIGHT_PACK[i]) GL11C.glPixelStorei(PACK_PARAMETERS[i], TIGHT_PACK[i]);
            }
            GL11C.glReadPixels(x, y, SLOT, SLOT, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, pixels);
        } finally {
            for (int i = 0; i < PACK_PARAMETERS.length; i++) {
                if (previousPack.get(i) != TIGHT_PACK[i]) GL11C.glPixelStorei(PACK_PARAMETERS[i], previousPack.get(i));
            }
            if (previousBuffer != 0) GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, previousBuffer);
        }
    }

    @Override
    public void close() {
        GL30C.glDeleteFramebuffers(readFramebuffer);
        atlas.close();
    }
}
