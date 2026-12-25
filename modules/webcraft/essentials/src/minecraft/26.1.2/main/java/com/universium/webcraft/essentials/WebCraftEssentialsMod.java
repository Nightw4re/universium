package com.universium.webcraft.essentials;

import com.universium.webcraft.api.RegisterWebCraftFeedsEvent;
import com.universium.webcraft.catalog.WebCraftCatalogMod;
import com.universium.webcraft.designs.WebCraftDesignsMod;
import com.universium.webcraft.equipment.WebCraftEquipmentMod;
import com.universium.webcraft.essentials.attribution.ModAttributionRoute;
import com.universium.webcraft.essentials.accounts.AccountLinkFeature;
import com.universium.webcraft.essentials.players.PlayerFeeds;
import com.universium.webcraft.essentials.server.ServerMetricsFeature;
import com.universium.webcraft.quests.WebCraftQuestsMod;
import net.minecraft.util.Util;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

/** Registers the optional WebCraft Minecraft integrations. */
@Mod("webcraft_essentials")
public final class WebCraftEssentialsMod {
    private ModAttributionRoute attribution;

    public WebCraftEssentialsMod(IEventBus modBus, ModContainer container) {
        new WebCraftCatalogMod(modBus);
        new WebCraftDesignsMod(modBus);
        new WebCraftEquipmentMod(modBus, container);
        new AccountLinkFeature(NeoForge.EVENT_BUS);
        new ServerMetricsFeature(modBus, NeoForge.EVENT_BUS, container);
        boolean questsAvailable = available("ftbquests", "26.1.2.10") && available("ftbteams", "26.1.2.5")
                && available("ftblibrary", "26.1.2.12");
        if (questsAvailable) {
            new WebCraftQuestsMod(modBus);
        }
        new PlayerFeeds(NeoForge.EVENT_BUS, questsAvailable ? WebCraftQuestsMod::completedCounts : null);
        NeoForge.EVENT_BUS.addListener(this::registerFeeds);
        NeoForge.EVENT_BUS.addListener(this::resetAttribution);
    }

    private static boolean available(String id, String minimum) {
        return ModList.get().getModContainerById(id)
                .map(mod -> mod.getModInfo().getVersion().compareTo(new DefaultArtifactVersion(minimum)) >= 0)
                .orElse(false);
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
