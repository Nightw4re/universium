package com.universium.webcraft.forge;

import com.universium.webcraft.core.WebCraftCoreMod;
import com.universium.webcraft.exporter.WebCraftExporterMod;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Feeds Forge's events into the ones WebCraft listens for. */
@Mod(WebCraftCoreMod.MOD_ID)
public final class WebCraftForge {
    private boolean modulesCollected;

    public WebCraftForge(FMLJavaModLoadingContext context) {
        var container = ModList.get().getModContainerById(WebCraftCoreMod.MOD_ID).orElseThrow()
                .connect(context.getModBusGroup());
        new WebCraftCoreMod(container.modBus(), container);

        var bus = NeoForge.EVENT_BUS;
        net.minecraftforge.event.server.ServerAboutToStartEvent.BUS.addListener(event -> {
            // Every mod has been constructed by now.
            if (!modulesCollected) {
                modulesCollected = true;
                ModLoader.postEvent(new FMLCommonSetupEvent());
            }
            bus.post(new ServerAboutToStartEvent(event.getServer()));
        });
        net.minecraftforge.event.server.ServerStartedEvent.BUS.addListener(
                event -> { bus.post(new ServerStartedEvent(event.getServer())); });
        net.minecraftforge.event.server.ServerStoppingEvent.BUS.addListener(
                event -> { bus.post(new ServerStoppingEvent(event.getServer())); });
        net.minecraftforge.event.server.ServerStoppedEvent.BUS.addListener(
                event -> { bus.post(new ServerStoppedEvent(event.getServer())); });
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> { bus.post(new ServerTickEvent.Post(event.server())); });
        net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent.BUS.addListener(
                event -> { bus.post(new PlayerEvent.PlayerLoggedInEvent(event.getEntity())); });
        net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(
                event -> { bus.post(new PlayerEvent.PlayerLoggedOutEvent(event.getEntity())); });
        net.minecraftforge.event.RegisterCommandsEvent.BUS.addListener(
                event -> { bus.post(new RegisterCommandsEvent(event.getDispatcher())); });

        if (FMLEnvironment.dist == Dist.CLIENT) WebCraftExporterMod.initialize(container);
    }
}
