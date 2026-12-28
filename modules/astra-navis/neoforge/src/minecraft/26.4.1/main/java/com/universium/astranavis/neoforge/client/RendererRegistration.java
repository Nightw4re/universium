package com.universium.astranavis.neoforge.client;

import com.universium.astranavis.client.UpgradeScreen;
import com.universium.astranavis.menu.UpgradeMenu;
import net.minecraft.world.inventory.MenuType;
import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.Content;
import com.universium.astranavis.client.ShipRenderer;
import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

final class RendererRegistration {
    private static final DependentDeferredRegister.EntityRenderers RENDERERS =
            DependentDeferredRegister.createEntityRenderers(AstraNavis.MOD_ID);

    private static final DependentDeferredRegister.MenuScreens SCREENS =
            DependentDeferredRegister.createMenuScreens(AstraNavis.MOD_ID);

    static {
        RENDERERS.registerRenderer(DeferredHolder.<EntityType<?>, EntityType<ShipEntity>>create(Registries.ENTITY_TYPE,
                Content.id("ship")), ShipRenderer::new);
        SCREENS.registerScreen(DeferredHolder.<MenuType<?>, MenuType<UpgradeMenu>>create(Registries.MENU,
                Content.id("upgrade")), UpgradeScreen::new);
    }

    private RendererRegistration() {
    }

    static void register(IEventBus modBus) {
        RENDERERS.register(modBus);
        SCREENS.register(modBus);
    }
}
