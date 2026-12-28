package com.universium.astrafabrica.neoforge.client;

import com.universium.astrafabrica.client.ArchiveScreen;
import com.universium.astrafabrica.client.MachineScreen;
import com.universium.astrafabrica.client.BulletRenderer;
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
                .registerEntityRenderer(Content.bullet.get(), BulletRenderer::new));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(Content.controllerMenu.get(),
                ControllerScreen::new));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(Content.deviceMenu.get(),
                DeviceScreen::new));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(Content.shieldMenu.get(),
                ShieldScreen::new));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(Content.archiveMenu.get(),
                ArchiveScreen::new));
        modBus.addListener(RegisterMenuScreensEvent.class, event -> Content.machineMenus.values()
                .forEach(menu -> event.register(menu.get(), MachineScreen::new)));
    }
}
