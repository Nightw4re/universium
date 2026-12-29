package com.universium.astranavis.forge.client;

import com.universium.astranavis.Content;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraftforge.client.event.ModelEvent;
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
        ModelEvent.BakeFluidModels.BUS.addListener(event -> Content.fluids.forEach((kind, fluid) -> {
            Material still = new Material(Content.id("block/" + kind.id));
            Material flow = new Material(Content.id("block/" + kind.id + "_flow"));
            event.register(fluid.get(), new FluidModel.Unbaked(still, flow, null, (BlockTintSource) null)
                    .bake(event.materials(), () -> "astranavis " + kind.id));
        }));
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
