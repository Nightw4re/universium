package com.universium.astrafabrica.fabric.client;

import com.universium.astrafabrica.client.ArchiveScreen;
import com.universium.astrafabrica.client.MachineScreen;
import net.minecraft.client.renderer.entity.EntityRenderers;
import com.universium.astrafabrica.client.BulletRenderer;
import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.client.DeviceScreen;
import com.universium.astrafabrica.client.ShieldScreen;
import com.universium.astrafabrica.screen.ShieldMenu;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register() {
        EntityRenderers.register(Content.bullet.get(), BulletRenderer::new);
        BlockEntityRenderers.register(Content.controller.get(), ControllerRenderer::new);
        MenuScreens.register(Content.controllerMenu.get(), ControllerScreen::new);
        MenuScreens.register(Content.deviceMenu.get(), DeviceScreen::new);
        MenuScreens.register(Content.shieldMenu.get(), ShieldScreen::new);
        MenuScreens.register(Content.archiveMenu.get(), ArchiveScreen::new);
        Content.machineMenus.values().forEach(menu -> MenuScreens.register(menu.get(), MachineScreen::new));
    }
}
