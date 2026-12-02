package com.universium.webcraft.api;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

/** Signals that the WebCraft listener finished binding, including after reload. */
public final class WebCraftListenerOpenedEvent extends Event {
    private final MinecraftServer server;

    public WebCraftListenerOpenedEvent(MinecraftServer server) {
        this.server = server;
    }

    public MinecraftServer server() {
        return server;
    }
}
