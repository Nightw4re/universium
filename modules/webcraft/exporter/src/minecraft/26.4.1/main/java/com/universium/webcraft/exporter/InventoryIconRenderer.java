package com.universium.webcraft.exporter;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiItemAtlas;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.nio.ByteOrder;
import java.util.Set;

/** Draws one item into an icon and reads it back through the GPU API, so it works on every graphics backend. */
final class InventoryIconRenderer implements AutoCloseable {
    static final int SIZE = 64;
    private static final int SLOT = 48;
    private static final int BORDER = (SIZE - SLOT) / 2;
    private static final long READ_TIMEOUT_NANOS = 5_000_000_000L;

    private final Minecraft minecraft;
    private final GuiItemAtlas atlas;
    private final GpuBuffer readback;

    InventoryIconRenderer(Minecraft minecraft) {
        this.minecraft = minecraft;
        atlas = new GuiItemAtlas(minecraft.gameRenderer.featureRenderDispatcher(),
                GuiItemAtlas.computeTextureSizeFor(SLOT, 1), SLOT);
        readback = RenderSystem.getDevice().createBuffer(() -> "WebCraft icon readback",
                GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, SLOT * SLOT * 4L);
    }

    PngPixels render(ItemStack stack) {
        RenderSystem.assertOnRenderThread();
        var state = new TrackingItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(state, DomumPreviewStacks.withDefaultMaterials(stack),
                ItemDisplayContext.GUI, minecraft.level, minecraft.player, 0);
        if (state.isEmpty() || !atlas.tryPrepareFor(Set.of(state.getModelIdentity()))) return null;
        RenderSystem.backupProjectionMatrix();
        try {
            var slot = atlas.getOrUpdate(state);
            if (slot == null) return null;
            var image = read(slot);
            return image.visible() ? image : null;
        } finally {
            RenderSystem.restoreProjectionMatrix();
            atlas.endFrame();
        }
    }

    private PngPixels read(GuiItemAtlas.SlotView slot) {
        int x = Math.round(slot.u0() * atlas.textureSize());
        int y = Math.round(slot.v1() * atlas.textureSize());
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToBuffer(slot.textureView().texture(), readback, 0L, 0, x, y, SLOT, SLOT);
        try (var fence = encoder.createFence()) {
            encoder.submit();
            if (!fence.awaitCompletion(READ_TIMEOUT_NANOS)) {
                throw new IllegalStateException("The GPU did not return an inventory preview in time");
            }
        }
        int[] image = new int[SIZE * SIZE];
        try (var mapped = readback.map(true, false)) {
            var pixels = mapped.data().order(ByteOrder.nativeOrder()).asIntBuffer();
            // The atlas is stored bottom row first.
            for (int row = 0; row < SLOT; row++) {
                pixels.get((SLOT - 1 - row) * SLOT, image, (row + BORDER) * SIZE + BORDER, SLOT);
            }
        }
        return new PngPixels(SIZE, SIZE, image);
    }

    @Override
    public void close() {
        readback.close();
        atlas.close();
    }
}
