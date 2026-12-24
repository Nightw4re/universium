package com.universium.astraporta.neoforge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.client.CoreScreen;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Screens of inventories, registered the way this version wants it. */
final class ScreenRegistration {
    static void register(IEventBus modBus) {
        DeferredRegister<MenuScreens.ScreenConstructor<?, ?>> screens = DeferredRegister.create(
                ClientRegistries.MENU_SCREEN, AstraPorta.MOD_ID);
        screens.register("portal_core", () -> (MenuScreens.ScreenConstructor<com.universium.astraporta.ui.CoreMenu,
                CoreScreen>) CoreScreen::new);
        screens.register(modBus);
    }

    private ScreenRegistration() {
    }
}
