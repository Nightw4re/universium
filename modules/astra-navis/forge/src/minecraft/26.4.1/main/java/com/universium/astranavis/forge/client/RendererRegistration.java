package com.universium.astranavis.forge.client;

import com.universium.astranavis.client.UpgradeScreen;
import com.universium.astranavis.menu.UpgradeMenu;
import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astranavis.AstraNavis;
import com.universium.astranavis.client.ShipRenderer;
import com.universium.astranavis.ship.ShipEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

/** Renderers are entries of a client registry here, named like the entity types they draw. */
final class RendererRegistration {
    static void register(BusGroup modBus) {
        DeferredRegister<EntityRendererProvider<?>> renderers = DeferredRegister.create(
                BuiltInClientRegistries.ENTITY_RENDERER.key(), AstraNavis.MOD_ID);
        renderers.register("ship", RendererRegistration::ship);
        renderers.register(modBus);
        DeferredRegister<MenuScreens.ScreenConstructor<?, ?>> screens = DeferredRegister.create(
                BuiltInClientRegistries.MENU_SCREEN.key(), AstraNavis.MOD_ID);
        screens.register("upgrade", RendererRegistration::screen);
        screens.register(modBus);
    }

    private static MenuScreens.ScreenConstructor<UpgradeMenu, UpgradeScreen> screen() {
        return UpgradeScreen::new;
    }

    private static EntityRendererProvider<ShipEntity> ship() {
        return ShipRenderer::new;
    }

    private RendererRegistration() {
    }
}
