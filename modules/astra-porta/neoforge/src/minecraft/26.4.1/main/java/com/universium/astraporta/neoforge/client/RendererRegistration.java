package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.block.CamoEntity;
import com.universium.astraporta.block.CoreEntity;
import com.universium.astraporta.client.GateRenderer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

final class RendererRegistration {
    private static final DependentDeferredRegister.BlockEntityRenderers RENDERERS =
            DependentDeferredRegister.createBlockEntityRenderers(AstraPorta.MOD_ID);

    static {
        RENDERERS.registerRenderer(RendererRegistration.<CoreEntity>type("portal_core"),
                context -> new GateRenderer<>(true));
        RENDERERS.registerRenderer(RendererRegistration.<CamoEntity>type("camouflage"),
                context -> new GateRenderer<>(false));
    }

    private RendererRegistration() {
    }

    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> type(String name) {
        return DeferredHolder.create(Registries.BLOCK_ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(AstraPorta.MOD_ID, name));
    }

    static void register(IEventBus modBus) {
        RENDERERS.register(modBus);
    }
}
