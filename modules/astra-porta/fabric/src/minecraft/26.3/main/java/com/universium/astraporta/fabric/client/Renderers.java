package com.universium.astraporta.fabric.client;

import com.universium.astraporta.Content;
import com.universium.astraporta.client.GateRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

final class Renderers {
    private Renderers() {
    }

    static void register() {
        BlockEntityRendererRegistry.register(Content.coreEntity.get(), context -> new GateRenderer<>(true));
        BlockEntityRendererRegistry.register(Content.camoEntity.get(), context -> new GateRenderer<>(false));
    }
}
