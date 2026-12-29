package com.universium.astranavis.fabric.client;

import com.universium.astranavis.Content;
import com.universium.astranavis.client.Deck;
import com.universium.astranavis.client.HelmHud;
import com.universium.astranavis.client.Keys;
import com.universium.astranavis.ship.ShipStatus;
import com.universium.astranavis.ship.ShipKeys;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import com.universium.astranavis.ship.ShipBlocks;
import com.universium.astranavis.ship.ShipEntity;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.color.block.BlockTintSource;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class AstraNavisFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Renderers.register();
        Content.fluids.forEach((kind, fluid) -> {
            Material still = new Material(Content.id("block/" + kind.id));
            Material flow = new Material(Content.id("block/" + kind.id + "_flow"));
            FluidRenderingRegistry.register(fluid.get(),
                    new FluidModel.Unbaked(still, flow, null, (BlockTintSource) null));
        });
        Keys.all(KeyMapping.Category.register(Keys.CATEGORY)).forEach(KeyMappingHelper::registerKeyMapping);
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            if (minecraft.player != null && ClientPlayNetworking.canSend(ShipKeys.TYPE)) {
                Keys.tick(minecraft.player, ClientPlayNetworking::send);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ShipBlocks.TYPE, (payload, context) -> {
            if (context.player().level().getEntity(payload.entity()) instanceof ShipEntity ship) {
                ship.receive(payload);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ShipStatus.TYPE,
                (payload, context) -> HelmHud.receive(payload));
        ClientTickEvents.START_CLIENT_TICK.register(minecraft -> {
            if (minecraft.player != null && !minecraft.isPaused()) {
                Deck.carry(minecraft.player);
            }
        });
    }
}
