package com.universium.astrafabrica.forge.client;

import com.universium.astrafabrica.client.ArchiveScreen;
import com.universium.astrafabrica.client.MachineScreen;
import com.universium.astrafabrica.client.BulletRenderer;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.client.DeviceScreen;
import com.universium.astrafabrica.client.ShieldScreen;
import com.universium.astrafabrica.screen.ShieldMenu;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register(Object modBus) {
        FMLClientSetupEvent.getBus((BusGroup) modBus).addListener(event -> event.enqueueWork(() -> {
            MenuScreens.register(Content.controllerMenu.get(), ControllerScreen::new);
            MenuScreens.register(Content.deviceMenu.get(), DeviceScreen::new);
            MenuScreens.register(Content.shieldMenu.get(), ShieldScreen::new);
            MenuScreens.register(Content.archiveMenu.get(), ArchiveScreen::new);
            Content.machineMenus.values().forEach(menu -> MenuScreens.register(menu.get(), MachineScreen::new));
        }));
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(event -> event
                .registerEntityRenderer(Content.bullet.get(), BulletRenderer::new));
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(event -> event
                .registerBlockEntityRenderer(Content.controller.get(), ControllerRenderer::new));
    }
}
