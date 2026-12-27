package com.universium.astrafabrica.fabric.client;

import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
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
        EntityRenderers.register(Content.bullet.get(), ThrownItemRenderer::new);
        BlockEntityRenderers.register(Content.controller.get(), ControllerRenderer::new);
        MenuScreens.register(Content.controllerMenu.get(), ControllerScreen::new);
        MenuScreens.register(Content.deviceMenu.get(), DeviceScreen::new);
        MenuScreens.register(Content.shieldMenu.get(), ShieldScreen::new);
    }
}
