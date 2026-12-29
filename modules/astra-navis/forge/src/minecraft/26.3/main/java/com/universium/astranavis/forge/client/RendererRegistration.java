package com.universium.astranavis.forge.client;

import com.universium.astranavis.client.UpgradeScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;

final class RendererRegistration {
    private RendererRegistration() {
    }

    static void register(BusGroup modBus) {
        FMLClientSetupEvent.getBus(modBus).addListener(event -> event.enqueueWork(
                () -> MenuScreens.register(Content.upgradeMenu.get(), UpgradeScreen::new)));
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(
                event -> event.registerEntityRenderer(Content.ship.get(), ShipRenderer::new));
    }
}
