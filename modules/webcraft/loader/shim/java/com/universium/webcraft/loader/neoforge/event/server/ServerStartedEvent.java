package com.universium.webcraft.loader.neoforge.event.server;

import com.universium.webcraft.loader.bus.api.Event;
import net.minecraft.server.MinecraftServer;

public final class ServerStartedEvent extends Event {
    private final MinecraftServer server;

    public ServerStartedEvent(MinecraftServer server) {
        this.server = server;
    }

    public MinecraftServer getServer() {
        return server;
    }
}
