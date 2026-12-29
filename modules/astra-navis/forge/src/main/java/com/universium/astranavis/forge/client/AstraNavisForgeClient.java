package com.universium.astranavis.forge.client;

import com.universium.astranavis.client.Deck;
import com.universium.astranavis.client.HelmHud;
import com.universium.astranavis.client.Keys;
import com.universium.astranavis.ship.ShipStatus;
import com.universium.astranavis.forge.Network;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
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
        RegisterKeyMappingsEvent.BUS.addListener(event ->
                Keys.all(KeyMapping.Category.register(Keys.CATEGORY)).forEach(event::register));
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null) {
                Keys.tick(minecraft.player,
                        keys -> Network.send(keys, minecraft.player.connection.getConnection()));
            }
        });
        TickEvent.ClientTickEvent.Pre.BUS.addListener(event -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && !minecraft.isPaused()) {
                Deck.carry(minecraft.player);
            }
        });
    }

    public static void show(ShipStatus status) {
        HelmHud.receive(status);
    }

    public static void show(ShipBlocks blocks) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(blocks.entity()) instanceof ShipEntity ship) {
            ship.receive(blocks);
        }
    }
}
