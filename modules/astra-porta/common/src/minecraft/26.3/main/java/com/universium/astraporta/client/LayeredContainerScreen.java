package com.universium.astraporta.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** A container screen that draws below its slots and writes above them, the same way on every supported version. */
abstract class LayeredContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    LayeredContainerScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    abstract void backdrop(GuiGraphicsExtractor graphics);

    /** Positions are from the corner of the window of the screen. */
    abstract void labels(GuiGraphicsExtractor graphics);

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        backdrop(graphics);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        labels(graphics);
    }
}
