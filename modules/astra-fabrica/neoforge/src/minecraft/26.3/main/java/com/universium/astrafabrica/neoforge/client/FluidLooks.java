package com.universium.astrafabrica.neoforge.client;

import com.universium.astrafabrica.Content;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;

/** What other mods draw the fluids of this one with. */
final class FluidLooks {
    private FluidLooks() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener(RegisterFluidModelsEvent.class, event -> Content.fluids.forEach((kind, fluid) -> {
            Material still = new Material(Content.id("block/" + kind.id));
            Material flow = new Material(Content.id("block/" + kind.id + "_flow"));
            event.register(new FluidModel.Unbaked(still, flow, null, (BlockTintSource) null), fluid.get());
        }));
    }
}
