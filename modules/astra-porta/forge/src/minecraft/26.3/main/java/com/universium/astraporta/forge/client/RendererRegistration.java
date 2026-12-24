package com.universium.astraporta.forge.client;

import com.universium.astraporta.Content;
import com.universium.astraporta.client.GateRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;

final class RendererRegistration {
    static void register(BusGroup modBus) {
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(event -> {
            event.registerBlockEntityRenderer(Content.coreEntity.get(), context -> new GateRenderer<>(true));
            event.registerBlockEntityRenderer(Content.camoEntity.get(), context -> new GateRenderer<>(false));
        });
    }

    private RendererRegistration() {
    }
}
