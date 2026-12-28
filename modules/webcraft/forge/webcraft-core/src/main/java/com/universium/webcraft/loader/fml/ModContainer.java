package com.universium.webcraft.loader.fml;

import com.universium.webcraft.api.WebCraftLegacySpec;
import com.universium.webcraft.loader.bus.api.IEventBus;
import com.universium.webcraft.loader.bus.api.SimpleEventBus;
import com.universium.webcraft.loader.fml.event.config.ModConfigEvent;
import com.universium.webcraft.loader.neoforgespi.language.IModInfo;
import fuzs.forgeconfigapiport.forge.api.v6.NeoForgeConfigRegistry;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.config.ModConfig;
import net.neoforged.fml.config.IConfigSpec;

public final class ModContainer {
    private final String id;
    private final IEventBus modBus = new SimpleEventBus();
    private BusGroup forgeBus;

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

    /** Connects the Forge bus of a WebCraft mod; its own entry point calls this first. */
    public ModContainer connect(BusGroup group) {
        forgeBus = group;
        net.minecraftforge.fml.event.config.ModConfigEvent.Loading.getBus(group)
                .addListener(event -> modBus.post(new ModConfigEvent.Loading(event.getConfig())));
        return this;
    }

    public void registerConfig(ModConfig.Type type, IConfigSpec spec, String fileName) {
        if (forgeBus == null) throw new IllegalStateException("Only a mod's own container registers its configuration");
        // The port takes a ModConfigSpec only; the wrapper for older keys changes nothing outside NeoForge.
        NeoForgeConfigRegistry.INSTANCE.register(id, type,
                spec instanceof WebCraftLegacySpec legacy ? legacy.delegate() : spec, fileName);
    }
}
