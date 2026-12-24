package com.universium.astranavis.neoforge;

import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.ship.Shipyard;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(AstraNavis.MOD_ID)
public final class AstraNavisNeoForge {
    public AstraNavisNeoForge(IEventBus modBus) {
        AstraNavis.init();
        Registration.register(modBus);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> Shipyard.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> Shipyard.stopping(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> Shipyard.stopped(event.getServer()));
    }
}
