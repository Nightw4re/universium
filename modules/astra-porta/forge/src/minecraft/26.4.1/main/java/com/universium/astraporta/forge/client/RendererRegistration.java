package com.universium.astraporta.forge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.client.GateRenderer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

/** Renderers are entries of a client registry here, named like the block entity types they draw. */
final class RendererRegistration {
    static void register(BusGroup modBus) {
        DeferredRegister<BlockEntityRendererProvider<?, ?>> renderers = DeferredRegister.create(
                BuiltInClientRegistries.BLOCK_ENTITY_RENDERER.key(), AstraPorta.MOD_ID);
        renderers.register("portal_core", () -> provider(true));
        renderers.register("camouflage", () -> provider(false));
        renderers.register(modBus);
    }

    private static BlockEntityRendererProvider<CamoEntity, GateRenderer.State> provider(boolean core) {
        return context -> new GateRenderer<>(core);
    }

    private RendererRegistration() {
    }
}
