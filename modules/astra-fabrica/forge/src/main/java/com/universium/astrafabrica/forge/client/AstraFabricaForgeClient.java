package com.universium.astrafabrica.forge.client;

import net.minecraftforge.eventbus.api.bus.BusGroup;

public final class AstraFabricaForgeClient {
    private AstraFabricaForgeClient() {
    }

    public static void register(BusGroup modBus) {
        ControllerRendering.register(modBus);
    }
}
