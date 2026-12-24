package com.universium.astraporta.neoforge.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A screen that draws below and above its widgets, the same way on every supported version. */
abstract class LayeredScreen extends Screen {
    LayeredScreen(Component title) {
        super(title);
    }

    abstract void backdrop(GuiGraphicsExtractor graphics);

    abstract void foreground(GuiGraphicsExtractor graphics);

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        backdrop(graphics);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        foreground(graphics);
    }
}
