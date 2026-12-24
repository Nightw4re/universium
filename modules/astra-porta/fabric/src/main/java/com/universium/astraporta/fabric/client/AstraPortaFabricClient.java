package com.universium.astraporta.fabric.client;

import com.universium.astraporta.client.ClientGates;
import com.universium.astraporta.ui.GateViewPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class AstraPortaFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientGates.toServer = ClientPlayNetworking::send;
        ClientPlayNetworking.registerGlobalReceiver(GateViewPayload.TYPE,
                (payload, context) -> ClientGates.show(payload));
        Renderers.register();
    }
}
