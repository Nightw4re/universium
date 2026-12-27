package com.universium.astrafabrica.neoforge.client;

import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.client.DeviceScreen;
import com.universium.astrafabrica.client.ShieldScreen;
import com.universium.astrafabrica.screen.ShieldMenu;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> event
                .registerBlockEntityRenderer(Content.controller.get(), ControllerRenderer::new));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> event
                .registerEntityRenderer(Content.bullet.get(), ThrownItemRenderer::new));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(Content.controllerMenu.get(),
                ControllerScreen::new));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(Content.deviceMenu.get(),
                DeviceScreen::new));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(Content.shieldMenu.get(),
                ShieldScreen::new));
    }
}
