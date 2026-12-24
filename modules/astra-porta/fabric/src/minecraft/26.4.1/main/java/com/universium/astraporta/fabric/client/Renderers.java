package com.universium.astraporta.fabric.client;

import com.universium.astraporta.Content;
import com.universium.astraporta.client.GateRenderer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.WritableRegistry;

final class Renderers {
    private Renderers() {
    }

    @SuppressWarnings("unchecked")
    static void register() {
        var registry = (WritableRegistry<BlockEntityRendererProvider<?, ?>>)
                BuiltInClientRegistries.BLOCK_ENTITY_RENDERER;
        BlockEntityRenderers.register(registry, Content.coreEntity.get(), context -> new GateRenderer<>(true));
        BlockEntityRenderers.register(registry, Content.camoEntity.get(), context -> new GateRenderer<>(false));
    }
}
