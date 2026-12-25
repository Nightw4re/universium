package com.universium.astranavis.forge.client;

import com.universium.astranavis.client.Deck;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;

public final class AstraNavisForgeClient {
    private AstraNavisForgeClient() {
    }

    public static void register(BusGroup modBus) {
        RendererRegistration.register(modBus);
        TickEvent.ClientTickEvent.Pre.BUS.addListener(event -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && !minecraft.isPaused()) {
                Deck.carry(minecraft.player);
            }
        });
    }

    public static void show(ShipBlocks blocks) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(blocks.entity()) instanceof ShipEntity ship) {
            ship.parts(blocks.parts());
        }
    }
}
