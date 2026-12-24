package com.universium.astraporta.fabric.client;

import com.universium.astraporta.Content;
import com.universium.astraporta.client.CoreScreen;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.WritableRegistry;

/** Screens of inventories, registered the way this version wants it. */
final class ScreenRegistration {
    @SuppressWarnings("unchecked")
    static void register() {
        var registry = (WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN;
        MenuScreens.register(registry, Content.coreMenu.get(), CoreScreen::new);
    }

    private ScreenRegistration() {
    }
}
