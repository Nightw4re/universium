package com.universium.astrafabrica.forge.client;

import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astrafabrica.motion.ControllerMenu;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.client.ControllerRenderState;
import com.universium.astrafabrica.client.ControllerRenderer;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register(Object modBus) {
        DeferredRegister<BlockEntityRendererProvider<?, ?>> renderers = DeferredRegister.create(
                BuiltInClientRegistries.BLOCK_ENTITY_RENDERER.key(), AstraFabrica.MOD_ID);
        renderers.register("motion_controller", ControllerRendering::controller);
        renderers.register((BusGroup) modBus);
        DeferredRegister<MenuScreens.ScreenConstructor<?, ?>> screens = DeferredRegister.create(
                BuiltInClientRegistries.MENU_SCREEN.key(), AstraFabrica.MOD_ID);
        screens.register("motion_controller", ControllerRendering::screen);
        screens.register((BusGroup) modBus);
    }

    private static MenuScreens.ScreenConstructor<ControllerMenu, ControllerScreen> screen() {
        return ControllerScreen::new;
    }

    private static BlockEntityRendererProvider<ControllerBlockEntity, ControllerRenderState> controller() {
        return ControllerRenderer::new;
    }
}
