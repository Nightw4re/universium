package com.universium.astrafabrica.fabric.client;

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
import com.universium.astrafabrica.Content;
import com.universium.astrafabrica.client.ControllerRenderState;
import com.universium.astrafabrica.client.ControllerRenderer;
import com.universium.astrafabrica.motion.ControllerBlockEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;

/** Has the controller drawn; each version of the game takes renderers its own way. */
final class ControllerRendering {
    private ControllerRendering() {
    }

    @SuppressWarnings("unchecked")
    static void register() {
        Registry.register((Registry<EntityRendererProvider<?>>) BuiltInClientRegistries.ENTITY_RENDERER,
                Content.id("bullet"), (EntityRendererProvider<Bullet>) BulletRenderer::new);
        Registry.register((Registry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                Content.id("motion_controller"),
                (BlockEntityRendererProvider<ControllerBlockEntity, ControllerRenderState>) ControllerRenderer::new);
        Registry.register((Registry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                Content.id("motion_controller"),
                (MenuScreens.ScreenConstructor<ControllerMenu, ControllerScreen>) ControllerScreen::new);
        Registry.register((Registry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                Content.id("device"), (MenuScreens.ScreenConstructor<DeviceMenu, DeviceScreen>) DeviceScreen::new);
        Registry.register((Registry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                Content.id("shield"), (MenuScreens.ScreenConstructor<ShieldMenu, ShieldScreen>) ShieldScreen::new);
        Registry.register((Registry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                Content.id("blueprint_archive"),
                (MenuScreens.ScreenConstructor<ArchiveMenu, ArchiveScreen>) ArchiveScreen::new);
        for (MachineKind kind : MachineKind.values()) {
            Registry.register((Registry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN,
                    Content.id(kind.block), MachineScreens.maker());
        }
    }
}
