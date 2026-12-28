package com.universium.astranavis.fabric.client;

import com.universium.astranavis.client.UpgradeScreen;
import com.universium.astranavis.menu.UpgradeMenu;
import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

final class Renderers {
    private Renderers() {
    }

    @SuppressWarnings("unchecked")
    static void register() {
        Registry.register((Registry<EntityRendererProvider<?>>) BuiltInClientRegistries.ENTITY_RENDERER,
                Identifier.fromNamespaceAndPath("astranavis", "ship"),
                (EntityRendererProvider<?>) (EntityRendererProvider<com.universium.astranavis.ship.ShipEntity>)
                        ShipRenderer::new);
        Registry.register((Registry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                Identifier.fromNamespaceAndPath("astranavis", "upgrade"),
                (MenuScreens.ScreenConstructor<UpgradeMenu, UpgradeScreen>) UpgradeScreen::new);
    }
}
