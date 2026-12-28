package com.universium.webcraft.loader.fml;

import com.universium.webcraft.loader.bus.api.IEventBus;
import com.universium.webcraft.loader.bus.api.SimpleEventBus;
import com.universium.webcraft.loader.fml.event.config.ModConfigEvent;
import com.universium.webcraft.loader.neoforgespi.language.IModInfo;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.api.v6.ModConfigEvents;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.neoforged.fml.config.IConfigSpec;

public final class ModContainer {
    private final String id;
    private final IEventBus modBus = new SimpleEventBus();
    private boolean watchingConfigs;

    ModContainer(String id) {
        this.id = id;
    }

    public String getModId() {
        return id;
    }

    public IEventBus modBus() {
        return modBus;
    }

    public IModInfo getModInfo() {
        return ModList.get().info(id);
    }

    public void registerConfig(ModConfig.Type type, IConfigSpec spec, String fileName) {
        if (!watchingConfigs) {
            watchingConfigs = true;
            ModConfigEvents.loading(id).register(config -> modBus.post(new ModConfigEvent.Loading(config)));
        }
        ConfigRegistry.INSTANCE.register(id, type, spec, fileName);
    }
}
