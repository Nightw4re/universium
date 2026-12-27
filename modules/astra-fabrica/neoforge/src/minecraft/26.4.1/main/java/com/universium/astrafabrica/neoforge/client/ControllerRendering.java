package com.universium.astrafabrica.neoforge.client;

import net.minecraft.world.inventory.MenuType;
import com.universium.astrafabrica.motion.ControllerMenu;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register(IEventBus modBus) {
        var renderers = DependentDeferredRegister.createBlockEntityRenderers(AstraFabrica.MOD_ID);
        renderers.registerRenderer(DeferredHolder.<BlockEntityType<?>, BlockEntityType<ControllerBlockEntity>>create(
                Registries.BLOCK_ENTITY_TYPE, Content.id("motion_controller")), ControllerRenderer::new);
        renderers.register(modBus);
        var screens = DependentDeferredRegister.createMenuScreens(AstraFabrica.MOD_ID);
        screens.registerScreen(DeferredHolder.<MenuType<?>, MenuType<ControllerMenu>>create(Registries.MENU,
                Content.id("motion_controller")), ControllerScreen::new);
        screens.register(modBus);
    }
}
