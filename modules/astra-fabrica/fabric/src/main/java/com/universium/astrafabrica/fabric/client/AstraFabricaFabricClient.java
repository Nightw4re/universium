package com.universium.astrafabrica.fabric.client;

import net.fabricmc.api.ClientModInitializer;

public final class AstraFabricaFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ControllerRendering.register();
    }
}
