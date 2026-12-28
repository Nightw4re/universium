package com.universium.webcraft.essentials.forge;

import com.universium.webcraft.essentials.WebCraftEssentialsMod;
import com.universium.webcraft.loader.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("webcraft_essentials")
public final class WebCraftEssentialsForge {
    public WebCraftEssentialsForge(FMLJavaModLoadingContext context) {
        var container = ModList.get().getModContainerById("webcraft_essentials").orElseThrow()
                .connect(context.getModBusGroup());
        new WebCraftEssentialsMod(container.modBus(), container);
    }
}
