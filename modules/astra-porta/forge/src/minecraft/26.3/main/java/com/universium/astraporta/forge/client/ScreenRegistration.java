package com.universium.astraporta.forge.client;

import com.universium.astraporta.Content;
import com.universium.astraporta.client.CoreScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Screens of inventories, registered the way this version wants it. */
final class ScreenRegistration {
    static void register(BusGroup modBus) {
        FMLClientSetupEvent.getBus(modBus).addListener(event -> event.enqueueWork(
                () -> MenuScreens.register(Content.coreMenu.get(), CoreScreen::new)));
    }

    private ScreenRegistration() {
    }
}
