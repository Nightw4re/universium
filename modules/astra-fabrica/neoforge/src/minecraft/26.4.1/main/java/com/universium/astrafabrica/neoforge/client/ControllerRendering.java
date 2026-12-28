package com.universium.astrafabrica.neoforge.client;

import com.universium.astrafabrica.archive.ArchiveMenu;
import com.universium.astrafabrica.client.ArchiveScreen;
import com.universium.astrafabrica.client.MachineScreens;
import com.universium.astrafabrica.client.MachineScreen;
import com.universium.astrafabrica.machine.MachineKind;
import com.universium.astrafabrica.machine.MachineMenu;
import com.universium.astrafabrica.turret.Bullet;
import net.minecraft.world.entity.EntityType;
import com.universium.astrafabrica.client.BulletRenderer;
import net.minecraft.world.inventory.MenuType;
import com.universium.astrafabrica.motion.ControllerMenu;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.screen.DeviceMenu;
import com.universium.astrafabrica.client.DeviceScreen;
import com.universium.astrafabrica.client.ShieldScreen;
import com.universium.astrafabrica.screen.ShieldMenu;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderer;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register(IEventBus modBus) {
        var renderers = DependentDeferredRegister.createBlockEntityRenderers(AstraFabrica.MOD_ID);
        renderers.registerRenderer(DeferredHolder.<BlockEntityType<?>, BlockEntityType<ControllerBlockEntity>>create(
                Registries.BLOCK_ENTITY_TYPE, Content.id("motion_controller")), ControllerRenderer::new);
        renderers.register(modBus);
        var entities = DependentDeferredRegister.createEntityRenderers(AstraFabrica.MOD_ID);
        entities.registerRenderer(DeferredHolder.<EntityType<?>, EntityType<Bullet>>create(Registries.ENTITY_TYPE,
                Content.id("bullet")), BulletRenderer::new);
        entities.register(modBus);
        var screens = DependentDeferredRegister.createMenuScreens(AstraFabrica.MOD_ID);
        screens.registerScreen(DeferredHolder.<MenuType<?>, MenuType<ControllerMenu>>create(Registries.MENU,
                Content.id("motion_controller")), ControllerScreen::new);
        screens.registerScreen(DeferredHolder.<MenuType<?>, MenuType<DeviceMenu>>create(Registries.MENU,
                Content.id("device")), DeviceScreen::new);
        screens.registerScreen(DeferredHolder.<MenuType<?>, MenuType<ShieldMenu>>create(Registries.MENU,
                Content.id("shield")), ShieldScreen::new);
        screens.registerScreen(DeferredHolder.<MenuType<?>, MenuType<ArchiveMenu>>create(Registries.MENU,
                Content.id("blueprint_archive")), ArchiveScreen::new);
        for (MachineKind kind : MachineKind.values()) {
            screens.registerScreen(DeferredHolder.<MenuType<?>, MenuType<MachineMenu>>create(Registries.MENU,
                    Content.id(kind.block)), MachineScreens.maker());
        }
        screens.register(modBus);
    }
}
