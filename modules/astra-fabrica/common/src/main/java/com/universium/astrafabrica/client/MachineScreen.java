package com.universium.astrafabrica.client;

import com.universium.astrafabrica.machine.MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The window of a machine: slots, a bar of how far the batch is and the energy. */
public class MachineScreen extends OpenSheet<MachineMenu> {
    private static final int BAR_X = 86;
    private static final int BAR_WIDTH = 40;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, MachineMenu.WIDTH, MachineMenu.HEIGHT);
    }

    @Override
    protected void written(GuiGraphicsExtractor graphics) {
        line(graphics, title, 8, 7);
        int x = leftPos + BAR_X;
        int y = topPos + MachineMenu.SLOTS_Y + 5;
        Panel.well(graphics, x, y, BAR_WIDTH, 7);
        if (menu.time() > 0) {
            int full = (BAR_WIDTH - 2) * menu.done() / menu.time();
            graphics.fill(x + 1, y + 1, x + 1 + full, y + 6, 0xFF3C9A5F);
        }
        line(graphics, Component.translatable("astrafabrica.machine.energy", menu.stored(), menu.kind.energy), 8, 62);
    }
}
