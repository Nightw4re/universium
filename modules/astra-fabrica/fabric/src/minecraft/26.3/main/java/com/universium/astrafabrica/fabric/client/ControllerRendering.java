package com.universium.astrafabrica.fabric.client;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register() {
        BlockEntityRenderers.register(Content.controller.get(), ControllerRenderer::new);
    }
}
