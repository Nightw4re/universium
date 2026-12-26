package com.universium.astrafabrica.forge.client;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register(Object modBus) {
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(event -> event
                .registerBlockEntityRenderer(Content.controller.get(), ControllerRenderer::new));
    }
}
