package com.universium.webcraft.loader.fml;

import com.universium.webcraft.loader.bus.api.Event;

public final class ModLoader {
    private ModLoader() {}

    /** Posts to the bus of every WebCraft mod. */
    public static <T extends Event> void postEvent(T event) {
        ModList.get().containers().forEach(container -> container.modBus().post(event));
    }
}
