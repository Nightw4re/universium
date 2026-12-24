package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.Content;
import com.universium.astraporta.client.GateRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class RendererRegistration {
    private RendererRegistration() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> {
            event.registerBlockEntityRenderer(Content.coreEntity.get(), context -> new GateRenderer<>(true));
            event.registerBlockEntityRenderer(Content.camoEntity.get(), context -> new GateRenderer<>(false));
        });
    }
}
