package com.universium.astrafabrica.fabric.client;

import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register() {
        BlockEntityRenderers.register(Content.controller.get(), ControllerRenderer::new);
        MenuScreens.register(Content.controllerMenu.get(), ControllerScreen::new);
    }
}
