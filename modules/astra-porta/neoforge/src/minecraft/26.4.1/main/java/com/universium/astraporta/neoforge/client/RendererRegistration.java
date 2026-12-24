package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.neoforge.Registration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

final class RendererRegistration {
    private static final DependentDeferredRegister.BlockEntityRenderers RENDERERS =
            DependentDeferredRegister.createBlockEntityRenderers(AstraPorta.MOD_ID);

    static {
        RENDERERS.registerRenderer(Registration.CORE_ENTITY, context -> new GateRenderer<>(true));
        RENDERERS.registerRenderer(Registration.CAMO_ENTITY, context -> new GateRenderer<>(false));
    }

    private RendererRegistration() {
    }

    static void register(IEventBus modBus) {
        RENDERERS.register(modBus);
    }
}
