package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.client.ClientGates;
import com.universium.astraporta.ui.GateViewPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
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
        ScreenRegistration.register(modBus);
        ClientGates.toServer = payload -> ClientPacketDistributor.sendToServer(payload);
        com.universium.astraporta.item.CoreStatus.toServer = ClientGates.toServer;
        RendererRegistration.register(modBus);
    }

    private static void apply() {
        if (SPEC.isLoaded()) {
            ClientGates.portalView = PORTAL_VIEW.get();
        }
    }

    private static void payloads(RegisterClientPayloadHandlersEvent event) {
        event.register(GateViewPayload.TYPE, (payload, context) -> ClientGates.show(payload));
        event.register(com.universium.astraporta.ui.CoreStatusPayload.TYPE,
                (payload, context) -> com.universium.astraporta.item.CoreStatus.answer(payload));
    }
}
