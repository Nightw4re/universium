package com.universium.webcraft.loader.fml.event.lifecycle;

import com.universium.webcraft.loader.bus.api.Event;

public final class FMLCommonSetupEvent extends Event {
    /** The loader layer posts this on the thread that starts the server, so the work runs right away. */
    public void enqueueWork(Runnable work) {
        work.run();
    }
}
