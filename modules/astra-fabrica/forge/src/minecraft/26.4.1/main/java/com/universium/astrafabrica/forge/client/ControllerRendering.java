package com.universium.astrafabrica.forge.client;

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
    }

    private static BlockEntityRendererProvider<ControllerBlockEntity, ControllerRenderState> controller() {
        return ControllerRenderer::new;
    }
}
