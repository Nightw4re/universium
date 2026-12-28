package com.universium.webcraft.fabric;

import com.universium.webcraft.essentials.WebCraftEssentialsMod;
import com.universium.webcraft.loader.fml.ModList;
import net.fabricmc.api.ModInitializer;

public final class WebCraftEssentialsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        WebCraftFabric.initialize();
        var container = ModList.get().getModContainerById("webcraft_essentials").orElseThrow();
        new WebCraftEssentialsMod(container.modBus(), container);
    }
}
