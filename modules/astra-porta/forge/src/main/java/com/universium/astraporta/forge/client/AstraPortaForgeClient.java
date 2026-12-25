package com.universium.astraporta.forge.client;

import com.universium.astraporta.client.ClientGates;
import com.universium.astraporta.forge.Network;
import net.minecraftforge.eventbus.api.bus.BusGroup;

public final class AstraPortaForgeClient {
    private AstraPortaForgeClient() {
    }

    public static void register(BusGroup modBus) {
        ClientGates.toServer = Network::toServer;
        com.universium.astraporta.item.CoreStatus.toServer = ClientGates.toServer;
        RendererRegistration.register(modBus);
        ScreenRegistration.register(modBus);
    }
}
