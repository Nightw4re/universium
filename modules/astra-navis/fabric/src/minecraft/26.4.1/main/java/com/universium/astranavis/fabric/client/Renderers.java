package com.universium.astranavis.fabric.client;

import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

final class Renderers {
    private Renderers() {
    }

    @SuppressWarnings("unchecked")
    static void register() {
        Registry.register((Registry<EntityRendererProvider<?>>) BuiltInClientRegistries.ENTITY_RENDERER,
                Identifier.fromNamespaceAndPath("astranavis", "ship"),
                (EntityRendererProvider<?>) (EntityRendererProvider<com.universium.astranavis.ship.ShipEntity>)
                        ShipRenderer::new);
    }
}
