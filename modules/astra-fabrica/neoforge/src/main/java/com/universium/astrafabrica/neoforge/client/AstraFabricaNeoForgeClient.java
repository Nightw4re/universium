package com.universium.astrafabrica.neoforge.client;

import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import com.universium.astrafabrica.client.Disguises;
import com.universium.astrafabrica.camo.CamoLooks;
import com.universium.astrafabrica.AstraFabrica;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(value = AstraFabrica.MOD_ID, dist = Dist.CLIENT)
public final class AstraFabricaNeoForgeClient {
    public AstraFabricaNeoForgeClient(IEventBus modBus) {
        ControllerRendering.register(modBus);
        modBus.addListener(RegisterClientPayloadHandlersEvent.class,
                event -> event.register(CamoLooks.TYPE, (payload, context) -> Disguises.receive(payload)));
    }
}
