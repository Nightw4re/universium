package com.universium.astranavis.forge.client;

import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;

final class RendererRegistration {
    private RendererRegistration() {
    }

    static void register(BusGroup modBus) {
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(
                event -> event.registerEntityRenderer(Content.ship.get(), ShipRenderer::new));
    }
}
