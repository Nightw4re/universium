package com.universium.astrafabrica.forge.client;

import com.universium.astrafabrica.Content;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.color.block.BlockTintSource;
import com.universium.astrafabrica.client.Outlining;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;

public final class AstraFabricaForgeClient {
    private AstraFabricaForgeClient() {
    }

    public static void register(BusGroup modBus) {
        ControllerRendering.register(modBus);
        ModelEvent.BakeFluidModels.BUS.addListener(event -> Content.fluids.forEach((kind, fluid) -> {
            Material still = new Material(Content.id("block/" + kind.id));
            Material flow = new Material(Content.id("block/" + kind.id + "_flow"));
            event.register(fluid.get(), new FluidModel.Unbaked(still, flow, null, (BlockTintSource) null)
                    .bake(event.materials(), () -> "astrafabrica " + kind.id));
        }));
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> Outlining.tick());
    }
}
