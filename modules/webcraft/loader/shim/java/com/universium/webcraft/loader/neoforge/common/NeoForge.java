package com.universium.webcraft.loader.neoforge.common;

import com.universium.webcraft.loader.bus.api.IEventBus;
import com.universium.webcraft.loader.bus.api.SimpleEventBus;

/** The game bus. Add-ons outside NeoForge listen for the WebCraft API events here. */
public final class NeoForge {
    public static final IEventBus EVENT_BUS = new SimpleEventBus();

    private NeoForge() {}
}
