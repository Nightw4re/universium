package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.neoforge.ClientSwitches;
import com.universium.astraporta.ui.GateViewPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@Mod(value = AstraPorta.MOD_ID, dist = Dist.CLIENT)
public final class AstraPortaClient {
    private static final ModConfigSpec.Builder SETTINGS = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue PORTAL_VIEW = SETTINGS
            .comment("Show destinations through gates; off draws the water surface instead")
            .define("portalView", true);
    private static final ModConfigSpec SPEC = SETTINGS.build();

    public AstraPortaClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
        modBus.addListener(ModConfigEvent.Loading.class, event -> apply());
        modBus.addListener(ModConfigEvent.Reloading.class, event -> apply());
        modBus.addListener(AstraPortaClient::payloads);
        RendererRegistration.register(modBus);
    }

    private static void apply() {
        if (SPEC.isLoaded()) {
            ClientSwitches.portalView = PORTAL_VIEW.get();
        }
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
