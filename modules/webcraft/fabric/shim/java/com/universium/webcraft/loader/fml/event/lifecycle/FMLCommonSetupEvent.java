package com.universium.webcraft.loader.fml.event.lifecycle;

import com.universium.webcraft.loader.bus.api.Event;

public final class FMLCommonSetupEvent extends Event {
    /** Fabric starts the server on the thread that asks, so the work runs right away. */
    public void enqueueWork(Runnable work) {
        work.run();
    }
}
