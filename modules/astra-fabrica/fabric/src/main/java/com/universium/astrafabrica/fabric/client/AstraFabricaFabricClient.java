package com.universium.astrafabrica.fabric.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.universium.astrafabrica.client.Disguises;
import com.universium.astrafabrica.client.Outlining;
import com.universium.astrafabrica.outline.ShownOutline;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.universium.astrafabrica.camo.CamoLooks;
import net.fabricmc.api.ClientModInitializer;

public final class AstraFabricaFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ControllerRendering.register();
        ClientPlayNetworking.registerGlobalReceiver(CamoLooks.TYPE,
                (payload, context) -> Disguises.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(ShownOutline.TYPE,
                (payload, context) -> Outlining.receive(payload));
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> Outlining.tick());
    }
}
