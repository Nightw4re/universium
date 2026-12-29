package com.universium.astrafabrica.neoforge.client;

import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import com.universium.astrafabrica.client.Disguises;
import com.universium.astrafabrica.client.Outlining;
import com.universium.astrafabrica.outline.ShownOutline;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import com.universium.astrafabrica.camo.CamoLooks;
import com.universium.astrafabrica.AstraFabrica;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.bus.api.EventPriority;
import com.universium.astrafabrica.SyncedRecipes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(value = AstraFabrica.MOD_ID, dist = Dist.CLIENT)
public final class AstraFabricaNeoForgeClient {
    public AstraFabricaNeoForgeClient(IEventBus modBus) {
        ControllerRendering.register(modBus);
        // Before the viewers of recipes hear of them.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RecipesReceivedEvent.class,
                event -> SyncedRecipes.receive(event.getRecipeMap().values()));
        FluidLooks.register(modBus);
        modBus.addListener(RegisterClientPayloadHandlersEvent.class,
                event -> {
                    event.register(CamoLooks.TYPE, (payload, context) -> Disguises.receive(payload));
                    event.register(ShownOutline.TYPE, (payload, context) -> Outlining.receive(payload));
                });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> Outlining.tick());
    }
}
