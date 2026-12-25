package com.universium.astranavis.fabric.client;

import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import net.minecraft.client.renderer.entity.EntityRenderers;

final class Renderers {
    private Renderers() {
    }

    static void register() {
        EntityRenderers.register(Content.ship.get(), ShipRenderer::new);
    }
}
