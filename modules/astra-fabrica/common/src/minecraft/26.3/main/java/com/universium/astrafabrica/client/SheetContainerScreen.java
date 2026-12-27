package com.universium.astrafabrica.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * A window with slots on a sheet drawn here, with everything written on it; each version of the game draws backgrounds
 * and labels its own way.
 */
abstract class SheetContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    SheetContainerScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    /** Draws the sheet and all that lies under the slots and widgets. */
    abstract void sheet(GuiGraphicsExtractor graphics);

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        extractTransparentBackground(graphics);
        sheet(graphics);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }
}
