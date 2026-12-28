package com.universium.astranavis.neoforge.client;

import com.universium.astranavis.client.UpgradeScreen;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class RendererRegistration {
    private RendererRegistration() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
                event -> event.registerEntityRenderer(Content.ship.get(), ShipRenderer::new));
        modBus.addListener(RegisterMenuScreensEvent.class,
                event -> event.register(Content.upgradeMenu.get(), UpgradeScreen::new));
    }
}
