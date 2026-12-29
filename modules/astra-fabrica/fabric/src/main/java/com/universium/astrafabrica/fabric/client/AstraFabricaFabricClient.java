package com.universium.astrafabrica.fabric.client;

import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.SyncedRecipes;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.color.block.BlockTintSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.universium.astrafabrica.client.Disguises;
import com.universium.astrafabrica.client.Outlining;
import com.universium.astrafabrica.outline.ShownOutline;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.universium.astrafabrica.camo.CamoLooks;
import net.fabricmc.api.ClientModInitializer;

public final class AstraFabricaFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Before the viewers of recipes hear of them.
        Identifier first = Content.id("recipes");
        ClientRecipeSynchronizedEvent.EVENT.addPhaseOrdering(first, Event.DEFAULT_PHASE);
        ClientRecipeSynchronizedEvent.EVENT.register(first,
                (client, recipes) -> SyncedRecipes.receive(recipes.recipes()));
        Content.fluids.forEach((kind, fluid) -> {
            Material still = new Material(Content.id("block/" + kind.id));
            Material flow = new Material(Content.id("block/" + kind.id + "_flow"));
            FluidRenderingRegistry.register(fluid.get(), new FluidModel.Unbaked(still, flow, null, (BlockTintSource) null));
        });
        ControllerRendering.register();
        ClientPlayNetworking.registerGlobalReceiver(CamoLooks.TYPE,
                (payload, context) -> Disguises.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(ShownOutline.TYPE,
                (payload, context) -> Outlining.receive(payload));
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> Outlining.tick());
    }
}
