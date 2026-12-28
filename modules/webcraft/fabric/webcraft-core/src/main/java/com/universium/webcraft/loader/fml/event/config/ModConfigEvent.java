package com.universium.webcraft.loader.fml.event.config;

import com.universium.webcraft.loader.bus.api.Event;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;

public abstract class ModConfigEvent extends Event {
    private final ModConfig config;

    ModConfigEvent(ModConfig config) {
        this.config = config;
    }

    public ModConfig getConfig() {
        return config;
    }

    public static final class Loading extends ModConfigEvent {
        public Loading(ModConfig config) {
            super(config);
        }
    }
}
