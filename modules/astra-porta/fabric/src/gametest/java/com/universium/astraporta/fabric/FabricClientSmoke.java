package com.universium.astraporta.fabric;

import com.universium.astraporta.gametest.ClientSmoke;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Ticks the shared client smoke test when the system property {@code astraporta.smoke} is set. */
public final class FabricClientSmoke implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if (Boolean.getBoolean("astraporta.smoke")) {
            ClientSmoke smoke = new ClientSmoke(FabricLoader.getInstance()::isModLoaded);
            ClientTickEvents.END_CLIENT_TICK.register(smoke::tick);
        }
    }
}
