package com.universium.astrafabrica.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** The sheet of this mod's windows, for mods that build on it. */
public abstract class OpenSheet<T extends AbstractContainerMenu> extends SheetContainerScreen<T> {
    protected OpenSheet(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    /** Draws what is written on the sheet, under the slots. */
    protected abstract void written(GuiGraphicsExtractor graphics);

    @Override
    final void sheet(GuiGraphicsExtractor graphics) {
        Panel.draw(graphics, leftPos, topPos, imageWidth, imageHeight);
        menu.slots.forEach(slot -> Panel.well(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18));
        written(graphics);
    }

    /** One line of dark text, at a place on the sheet. */
    protected void line(GuiGraphicsExtractor graphics, Component text, int x, int y) {
        graphics.text(font, Panel.ink(text), leftPos + x, topPos + y, 0xFF404040, false);
    }
}
