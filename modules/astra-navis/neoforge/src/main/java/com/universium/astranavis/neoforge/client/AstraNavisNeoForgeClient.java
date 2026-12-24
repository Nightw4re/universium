package com.universium.astranavis.neoforge.client;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.client.Deck;
import com.universium.astranavis.ship.ShipBlocks;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.universium.astranavis.ship.ShipEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@Mod(value = AstraNavis.MOD_ID, dist = Dist.CLIENT)
public final class AstraNavisNeoForgeClient {
    public AstraNavisNeoForgeClient(IEventBus modBus) {
        RendererRegistration.register(modBus);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Pre.class, event -> {
            if (event.getEntity() instanceof LocalPlayer player) {
                Deck.carry(player);
            }
        });
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event -> event.register(ShipBlocks.TYPE,
                (payload, context) -> {
                    if (context.player().level().getEntity(payload.entity()) instanceof ShipEntity ship) {
                        ship.parts(payload.parts());
                    }
                }));
    }
}
