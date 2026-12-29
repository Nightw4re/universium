package com.universium.webcraft.fabric;

import com.universium.webcraft.core.WebCraftCoreMod;
import com.universium.webcraft.loader.fml.ModList;
import com.universium.webcraft.loader.fml.ModLoader;
import com.universium.webcraft.loader.fml.event.lifecycle.FMLCommonSetupEvent;
import com.universium.webcraft.loader.neoforge.common.NeoForge;
import com.universium.webcraft.loader.neoforge.event.RegisterCommandsEvent;
import com.universium.webcraft.loader.neoforge.event.entity.player.PlayerEvent;
import com.universium.webcraft.loader.neoforge.event.server.ServerAboutToStartEvent;
import com.universium.webcraft.loader.neoforge.event.server.ServerStartedEvent;
import com.universium.webcraft.loader.neoforge.event.server.ServerStoppedEvent;
import com.universium.webcraft.loader.neoforge.event.server.ServerStoppingEvent;
import com.universium.webcraft.loader.neoforge.event.tick.ServerTickEvent;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;

/** Feeds Fabric's callbacks into the events WebCraft listens for. */
public final class WebCraftFabric implements ModInitializer {
    private static boolean initialized;
    private static boolean modulesCollected;

    @Override
    public void onInitialize() {
        initialize();
    }

    /** Add-ons call this before registering, so that Core's listeners always come first. */
    public static synchronized void initialize() {
        if (initialized) return;
        initialized = true;
        var container = ModList.get().getModContainerById(WebCraftCoreMod.MOD_ID).orElseThrow();
        new WebCraftCoreMod(container.modBus(), container);

        var bus = NeoForge.EVENT_BUS;
        // After the default phase, in which server configurations are loaded.
        Identifier late = Identifier.fromNamespaceAndPath(WebCraftCoreMod.MOD_ID, "after_configs");
        ServerLifecycleEvents.SERVER_STARTING.addPhaseOrdering(Event.DEFAULT_PHASE, late);
        ServerLifecycleEvents.SERVER_STARTING.register(late, server -> {
            if (!modulesCollected) {
                modulesCollected = true;
                ModLoader.postEvent(new FMLCommonSetupEvent());
            }
            bus.post(new ServerAboutToStartEvent(server));
        });
        ServerLifecycleEvents.SERVER_STARTED.register(server -> bus.post(new ServerStartedEvent(server)));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> bus.post(new ServerStoppingEvent(server)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> bus.post(new ServerStoppedEvent(server)));
        ServerTickEvents.END_SERVER_TICK.register(server -> bus.post(new ServerTickEvent.Post(server)));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                bus.post(new PlayerEvent.PlayerLoggedInEvent(handler.getPlayer())));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                bus.post(new PlayerEvent.PlayerLoggedOutEvent(handler.getPlayer())));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                bus.post(new RegisterCommandsEvent(dispatcher)));
    }
}
