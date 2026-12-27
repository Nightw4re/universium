package com.universium.astrafabrica.fabric.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.universium.astrafabrica.client.Disguises;
import com.universium.astrafabrica.camo.CamoLooks;
import net.fabricmc.api.ClientModInitializer;

public final class AstraFabricaFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ControllerRendering.register();
        ClientPlayNetworking.registerGlobalReceiver(CamoLooks.TYPE,
                (payload, context) -> Disguises.receive(payload));
    }
}
