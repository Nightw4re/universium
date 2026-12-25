package com.universium.astraporta.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button without a frame that draws its own line of text, the same way on every supported version. */
abstract class TextButton extends Button {
    TextButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    abstract void draw(GuiGraphicsExtractor graphics);

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        draw(graphics);
    }
}
