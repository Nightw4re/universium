package com.universium.astrafabrica.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A screen of widgets on a sheet; each version of the game draws backgrounds its own way. */
abstract class BareScreen extends Screen {
    private int sheetX;
    private int sheetY;
    private int sheetWidth;
    private int sheetHeight;
    private boolean dimmed;

    BareScreen(Component title) {
        super(title);
    }

    /** Where the sheet lies; {@code dim} darkens the world around it, as the game's containers do. */
    void sheet(int x, int y, int width, int height, boolean dim) {
        sheetX = x;
        sheetY = y;
        sheetWidth = width;
        sheetHeight = height;
        dimmed = dim;
    }

    /** Whether the sheet is on the screen and every widget, with its whole text, on the sheet. */
    public boolean framed() {
        return sheetX >= 0 && sheetY >= 0 && sheetX + sheetWidth <= width && sheetY + sheetHeight <= height
                && children().stream().allMatch(child -> !(child instanceof AbstractWidget widget)
                        || widget.getX() >= sheetX && widget.getY() >= sheetY
                        && widget.getX() + widget.getWidth() <= sheetX + sheetWidth
                        && widget.getY() + widget.getHeight() <= sheetY + sheetHeight
                        && (widget instanceof MultiLineTextWidget
                                || font.width(widget.getMessage()) <= widget.getWidth()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        if (dimmed) {
            extractTransparentBackground(graphics);
        }
        Panel.draw(graphics, sheetX, sheetY, sheetWidth, sheetHeight);
    }
}
