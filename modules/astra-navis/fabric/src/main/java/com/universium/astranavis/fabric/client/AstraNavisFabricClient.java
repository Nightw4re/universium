package com.universium.astranavis.fabric.client;

import com.universium.astranavis.client.Deck;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class AstraNavisFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Renderers.register();
        ClientPlayNetworking.registerGlobalReceiver(ShipBlocks.TYPE, (payload, context) -> {
            if (context.player().level().getEntity(payload.entity()) instanceof ShipEntity ship) {
                ship.parts(payload.parts());
            }
        });
        ClientTickEvents.START_CLIENT_TICK.register(minecraft -> {
            if (minecraft.player != null && !minecraft.isPaused()) {
                Deck.carry(minecraft.player);
            }
        });
    }
}
