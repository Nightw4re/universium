package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.ui.GateViewPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@Mod(value = AstraPorta.MOD_ID, dist = Dist.CLIENT)
public final class AstraPortaClient {
    public AstraPortaClient(IEventBus modBus) {
        modBus.addListener(AstraPortaClient::payloads);
        RendererRegistration.register(modBus);
    }

    private static void payloads(RegisterClientPayloadHandlersEvent event) {
        event.register(GateViewPayload.TYPE, (payload, context) -> show(payload));
    }

    private static void show(GateViewPayload payload) {
        var gui = Minecraft.getInstance().gui;
        if (gui.screen() instanceof GateScreen screen) {
            screen.update(payload.data());
        } else if (payload.data().getBooleanOr("opening", false) && gui.screen() == null) {
            // Only a request of the player opens it; a late answer to a closed screen does not.
            gui.setScreen(new GateScreen(payload.data()));
        }
    }
}
