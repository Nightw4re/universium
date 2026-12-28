package com.universium.astrafabrica.forge.client;

import com.universium.astrafabrica.client.Outlining;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;

public final class AstraFabricaForgeClient {
    private AstraFabricaForgeClient() {
    }

    public static void register(BusGroup modBus) {
        ControllerRendering.register(modBus);
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> Outlining.tick());
    }
}
