package com.universium.astrafabrica.neoforge;

import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.air.Breathing;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(AstraFabrica.MOD_ID)
public final class AstraFabricaNeoForge {
    public AstraFabricaNeoForge(IEventBus modBus) {
        Registration.register(modBus);
        modBus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(Capabilities.Energy.BLOCK,
                Content.energyInterface.get(), (port, side) -> new EnergyPort(port)));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> Breathing.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> Breathing.stopped(event.getServer()));
    }
}
