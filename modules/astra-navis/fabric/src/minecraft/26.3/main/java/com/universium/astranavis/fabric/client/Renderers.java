package com.universium.astranavis.fabric.client;

import com.universium.astranavis.client.UpgradeScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import net.minecraft.client.renderer.entity.EntityRenderers;

final class Renderers {
    private Renderers() {
    }

    static void register() {
        EntityRenderers.register(Content.ship.get(), ShipRenderer::new);
        MenuScreens.register(Content.upgradeMenu.get(), UpgradeScreen::new);
    }
}
