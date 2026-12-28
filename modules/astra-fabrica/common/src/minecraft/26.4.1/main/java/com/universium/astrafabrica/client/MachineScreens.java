package com.universium.astrafabrica.client;

import com.universium.astrafabrica.machine.MachineMenu;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * The maker of the machines' window, a new one each time it is asked: this version keeps them in a registry, which
 * takes no thing twice, and one maker serves several kinds of machine.
 */
public final class MachineScreens {
    private MachineScreens() {
    }

    public static MenuScreens.ScreenConstructor<MachineMenu, MachineScreen> maker() {
        return new MenuScreens.ScreenConstructor<>() {
            @Override
            public MachineScreen create(MachineMenu menu, Inventory inventory, Component title) {
                return new MachineScreen(menu, inventory, title);
            }
        };
    }
}
