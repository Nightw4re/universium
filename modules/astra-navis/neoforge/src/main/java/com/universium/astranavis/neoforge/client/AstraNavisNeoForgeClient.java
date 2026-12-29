package com.universium.astranavis.neoforge.client;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.client.Deck;
import com.universium.astranavis.client.HelmHud;
import com.universium.astranavis.client.Keys;
import com.universium.astranavis.ship.ShipStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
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
        FluidLooks.register(modBus);
        modBus.addListener(RegisterKeyMappingsEvent.class, event -> {
            KeyMapping.Category category = new KeyMapping.Category(Keys.CATEGORY);
            event.registerCategory(category);
            Keys.all(category).forEach(event::register);
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                Keys.tick(player, ClientPacketDistributor::sendToServer);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Pre.class, event -> {
            if (event.getEntity() instanceof LocalPlayer player) {
                Deck.carry(player);
            }
        });
        modBus.addListener(RegisterClientPayloadHandlersEvent.class,
                event -> event.register(ShipStatus.TYPE, (payload, context) -> HelmHud.receive(payload)));
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event -> event.register(ShipBlocks.TYPE,
                (payload, context) -> {
                    if (context.player().level().getEntity(payload.entity()) instanceof ShipEntity ship) {
                        ship.receive(payload);
                    }
                }));
    }
}
