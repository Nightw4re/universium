package com.universium.astraporta.forge.client;

import com.universium.astraporta.AstraPorta;
import com.universium.astraporta.client.CoreScreen;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

/** Screens of inventories, registered the way this version wants it. */
final class ScreenRegistration {
    static void register(BusGroup modBus) {
        DeferredRegister<MenuScreens.ScreenConstructor<?, ?>> screens = DeferredRegister.create(
                ClientRegistries.MENU_SCREEN, AstraPorta.MOD_ID);
        screens.register("portal_core", () -> (MenuScreens.ScreenConstructor<com.universium.astraporta.ui.CoreMenu,
                CoreScreen>) CoreScreen::new);
        screens.register(modBus);
    }

    private ScreenRegistration() {
    }
}
