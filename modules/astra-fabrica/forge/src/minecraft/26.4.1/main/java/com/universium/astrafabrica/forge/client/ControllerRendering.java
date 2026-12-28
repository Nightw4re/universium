package com.universium.astrafabrica.forge.client;

import com.universium.astrafabrica.archive.ArchiveMenu;
import com.universium.astrafabrica.client.ArchiveScreen;
import com.universium.astrafabrica.client.MachineScreens;
import com.universium.astrafabrica.client.MachineScreen;
import com.universium.astrafabrica.machine.MachineKind;
import com.universium.astrafabrica.machine.MachineMenu;
import com.universium.astrafabrica.turret.Bullet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.universium.astrafabrica.client.BulletRenderer;
import net.minecraft.client.gui.screens.MenuScreens;
import com.universium.astrafabrica.motion.ControllerMenu;
import com.universium.astrafabrica.client.ControllerScreen;
import com.universium.astrafabrica.screen.DeviceMenu;
import com.universium.astrafabrica.client.DeviceScreen;
import com.universium.astrafabrica.client.ShieldScreen;
import com.universium.astrafabrica.screen.ShieldMenu;
import com.universium.astrafabrica.AstraFabrica;
import com.universium.astrafabrica.client.ControllerRenderState;
import com.universium.astrafabrica.client.ControllerRenderer;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    static void register(Object modBus) {
        DeferredRegister<EntityRendererProvider<?>> entities = DeferredRegister.create(
                BuiltInClientRegistries.ENTITY_RENDERER.key(), AstraFabrica.MOD_ID);
        entities.register("bullet", ControllerRendering::bullet);
        entities.register((BusGroup) modBus);
        DeferredRegister<BlockEntityRendererProvider<?, ?>> renderers = DeferredRegister.create(
                BuiltInClientRegistries.BLOCK_ENTITY_RENDERER.key(), AstraFabrica.MOD_ID);
        renderers.register("motion_controller", ControllerRendering::controller);
        renderers.register((BusGroup) modBus);
        DeferredRegister<MenuScreens.ScreenConstructor<?, ?>> screens = DeferredRegister.create(
                BuiltInClientRegistries.MENU_SCREEN.key(), AstraFabrica.MOD_ID);
        screens.register("motion_controller", ControllerRendering::screen);
        screens.register("device", ControllerRendering::device);
        screens.register("shield", ControllerRendering::shield);
        screens.register("blueprint_archive", ControllerRendering::archive);
        for (MachineKind kind : MachineKind.values()) {
            screens.register(kind.block, MachineScreens::maker);
        }
        screens.register((BusGroup) modBus);
    }

    private static MenuScreens.ScreenConstructor<ControllerMenu, ControllerScreen> screen() {
        return ControllerScreen::new;
    }

    private static MenuScreens.ScreenConstructor<DeviceMenu, DeviceScreen> device() {
        return DeviceScreen::new;
    }

    private static MenuScreens.ScreenConstructor<ArchiveMenu, ArchiveScreen> archive() {
        return ArchiveScreen::new;
    }

    private static MenuScreens.ScreenConstructor<ShieldMenu, ShieldScreen> shield() {
        return ShieldScreen::new;
    }

    private static EntityRendererProvider<Bullet> bullet() {
        return BulletRenderer::new;
    }

    private static BlockEntityRendererProvider<ControllerBlockEntity, ControllerRenderState> controller() {
        return ControllerRenderer::new;
    }
}
