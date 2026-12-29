package com.universium.astranavis.fabric;

import com.universium.astranavis.gametest.ClientSmoke;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Ticks the shared client smoke test when the system property {@code astranavis.smoke} is set. */
public final class FabricClientSmoke implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if (Boolean.getBoolean("astranavis.smoke")) {
            ClientSmoke smoke = new ClientSmoke();
            ClientTickEvents.END_CLIENT_TICK.register(smoke::tick);
        }
    }
}
