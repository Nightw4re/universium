package com.universium.astrafabrica.fabric.client;

import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astrafabrica.motion.ControllerMenu;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderState;
import com.universium.astrafabrica.client.ControllerRenderer;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    @SuppressWarnings("unchecked")
    static void register() {
        Registry.register((Registry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                Content.id("motion_controller"),
                (BlockEntityRendererProvider<ControllerBlockEntity, ControllerRenderState>) ControllerRenderer::new);
        Registry.register((Registry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                Content.id("motion_controller"),
                (MenuScreens.ScreenConstructor<ControllerMenu, ControllerScreen>) ControllerScreen::new);
    }
}
