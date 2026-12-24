package com.universium.astraporta.fabric.client;

import com.universium.astraporta.Content;
import com.universium.astraporta.client.CoreScreen;
import net.minecraft.client.gui.screens.MenuScreens;

/** Screens of inventories, registered the way this version wants it. */
final class ScreenRegistration {
    static void register() {
        MenuScreens.register(Content.coreMenu.get(), CoreScreen::new);
    }

    private ScreenRegistration() {
    }
}
