package com.universium.webcraft.essentials;

import com.universium.webcraft.api.RegisterWebCraftFeedsEvent;
import com.universium.webcraft.catalog.WebCraftCatalogMod;
import com.universium.webcraft.designs.WebCraftDesignsMod;
import com.universium.webcraft.equipment.WebCraftEquipmentMod;
import com.universium.webcraft.essentials.attribution.ModAttributionRoute;
import com.universium.webcraft.essentials.accounts.AccountLinkFeature;
import com.universium.webcraft.essentials.players.PlayerFeeds;
import com.universium.webcraft.essentials.server.ServerMetricsFeature;
import net.minecraft.util.Util;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Registers the optional WebCraft Minecraft integrations. */
@Mod("webcraft_essentials")
public final class WebCraftEssentialsMod {
    private ModAttributionRoute attribution;

    public WebCraftEssentialsMod(IEventBus modBus, ModContainer container) {
        new WebCraftCatalogMod(modBus);
        new WebCraftDesignsMod(modBus);
        new WebCraftEquipmentMod(modBus, container);
        new PlayerFeeds(NeoForge.EVENT_BUS);
        new AccountLinkFeature(NeoForge.EVENT_BUS);
        new ServerMetricsFeature(modBus, NeoForge.EVENT_BUS, container);
        EssentialsCompat.registerQuests(modBus);
        NeoForge.EVENT_BUS.addListener(RegisterWebCraftFeedsEvent.class, this::registerFeeds);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, this::resetAttribution);
    }

    private void registerFeeds(RegisterWebCraftFeedsEvent event) {
        if (!event.enabled(ModAttributionRoute.PATH)) return;
        if (attribution == null) attribution = new ModAttributionRoute(FMLPaths.GAMEDIR.get(), Util.ioPool());
        event.register(ModAttributionRoute.PATH, attribution);
    }

    private void resetAttribution(ServerStoppedEvent event) {
        attribution = null;
    }
}
