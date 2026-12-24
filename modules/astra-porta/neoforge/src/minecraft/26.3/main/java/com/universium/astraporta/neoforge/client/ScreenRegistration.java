package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.Content;
import com.universium.astraporta.client.CoreScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Screens of inventories, registered the way this version wants it. */
final class ScreenRegistration {
    static void register(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class,
                event -> event.register(Content.coreMenu.get(), CoreScreen::new));
    }

    private ScreenRegistration() {
    }
}
