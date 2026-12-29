package com.universium.webcraft.exporter;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The drawing signature of a screen differs between the 26.x versions. */
abstract class ExportScreenBase extends Screen {
    ExportScreenBase(Component title) {
        super(title);
    }

    protected abstract void extractContent(GuiGraphicsExtractor graphics);

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        extractContent(graphics);
    }
}
